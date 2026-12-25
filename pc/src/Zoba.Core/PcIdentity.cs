using System.Buffers.Text;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;

namespace Zoba.Core;

/// <summary>
/// The key this computer proves itself with. Phones learn its fingerprint from the QR code and
/// refuse to talk to anything else, so no certificate authority is involved.
/// </summary>
public sealed class PcIdentity : IDisposable
{
    private const string Name = "Identity";

    private PcIdentity(X509Certificate2 certificate)
    {
        Certificate = certificate;
        Pin = Base64Url.EncodeToString(SHA256.HashData(certificate.PublicKey.ExportSubjectPublicKeyInfo()));
    }

    public X509Certificate2 Certificate { get; }

    /// <summary>SHA-256 of the public key. It also names this computer.</summary>
    public string Pin { get; }

    public static PcIdentity LoadOrCreate(ISecretStore secrets)
    {
        var pfx = secrets.Load(Name);
        if (pfx is null)
        {
            pfx = Create();
            secrets.Save(Name, pfx);
        }
        try { return new PcIdentity(X509CertificateLoader.LoadPkcs12(pfx, null)); }
        finally { CryptographicOperations.ZeroMemory(pfx); }
    }

    private static byte[] Create()
    {
        using var key = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var request = new CertificateRequest("CN=Zoba PC", key, HashAlgorithmName.SHA256);
        // Phones check the key and not the dates; replacing the key means pairing every phone again.
        var from = new DateTimeOffset(2026, 1, 1, 0, 0, 0, TimeSpan.Zero);
        using var certificate = request.CreateSelfSigned(from, from.AddYears(100));
        return certificate.Export(X509ContentType.Pkcs12);
    }

    public void Dispose() => Certificate.Dispose();
}
