package com.zoba.remote.ui

import android.content.Context
import android.util.Log
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.zoba.remote.Outcome
import com.zoba.remote.OutcomeException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "QrScanner"
private const val DOWNLOAD_LIMIT_MS = 120_000L

/**
 * Opens the scanner that comes with Google Play services, so this app needs no camera permission.
 * Returns the text of the code, or null when the person closed the scanner.
 *
 * @param onDownload called when the scanner is not on the phone yet. Play services would fetch it by
 * itself, but then the first try just fails, so this waits for it.
 */
suspend fun scanPairingCode(context: Context, onDownload: () -> Unit): String? {
    val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
    val scanner = GmsBarcodeScanning.getClient(context, options)
    try {
        val available = ModuleInstall.getClient(context).areModulesAvailable(scanner).await().areModulesAvailable()
        if (!available) {
            onDownload()
            download(context, scanner)
        }
        val closed = CompletableDeferred<Unit>()
        // A closed scanner counts as a cancelled task, and awaiting one of those would cancel the caller.
        val scan = scanner.startScan().addOnCompleteListener { closed.complete(Unit) }
        closed.await()
        return if (scan.isCanceled) null else scan.await().rawValue
    } catch (e: ApiException) {
        Log.w(TAG, "Play services has no scanner", e)
    } catch (e: MlKitException) {
        Log.w(TAG, "The scanner failed", e)
        // Closing the scanner with the back button comes out as an internal error too.
        if (e.errorCode == MlKitException.INTERNAL) return null
    }
    throw OutcomeException(Outcome.SCANNER_FAILED)
}

private suspend fun download(context: Context, scanner: GmsBarcodeScanner) {
    val client = ModuleInstall.getClient(context)
    val installed = CompletableDeferred<Boolean>()
    val listener = InstallStatusListener { update ->
        when (update.installState) {
            InstallState.STATE_COMPLETED -> installed.complete(true)
            InstallState.STATE_CANCELED, InstallState.STATE_FAILED -> {
                Log.w(TAG, "The scanner was not downloaded, error ${update.errorCode}")
                installed.complete(false)
            }
        }
    }
    try {
        val request = ModuleInstallRequest.newBuilder().addApi(scanner).setListener(listener).build()
        if (client.installModules(request).await().areModulesAlreadyInstalled()) return
        val worked = withTimeoutOrNull(DOWNLOAD_LIMIT_MS) { installed.await() }
        if (worked != true) throw OutcomeException(Outcome.SCANNER_NOT_DOWNLOADED)
    } finally {
        client.unregisterListener(listener)
    }
}
