using System.ComponentModel;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Windows;
using System.Windows.Threading;

namespace Zoba.Settings;

public partial class MainWindow : Window
{
    private static readonly TimeSpan RefreshEvery = TimeSpan.FromSeconds(1);
    private readonly MainViewModel _model;

    internal MainWindow(MainViewModel model)
    {
        InitializeComponent();
        // A laptop screen at 150% has less room than this window wants, and would cut off its title bar.
        Height = Math.Min(Height, SystemParameters.WorkArea.Height);
        DataContext = _model = model;
        model.PropertyChanged += OnModelChanged;
        var timer = new DispatcherTimer { Interval = RefreshEvery };
        timer.Tick += async (_, _) => await model.RefreshAsync();
        Loaded += async (_, _) =>
        {
            await model.RefreshAsync();
            timer.Start();
            await model.LookIfDueAsync();
        };
        Closed += (_, _) =>
        {
            timer.Stop();
            // A code that nobody can see any more should not stay good.
            model.CancelPairingAtExit();
        };
    }

    private void OnModelChanged(object? sender, PropertyChangedEventArgs e)
    {
        if (e.PropertyName != nameof(MainViewModel.IsEditingPassword)) return;
        PasswordBox.Clear();
        if (_model.IsEditingPassword) Dispatcher.BeginInvoke(DispatcherPriority.Input, () => PasswordBox.Focus());
    }

    private async void OnSavePassword(object sender, RoutedEventArgs e)
    {
        if (_model.IsSavingPassword) return;
        // PasswordBox.Password would leave a copy in memory that cannot be wiped.
        using var secure = PasswordBox.SecurePassword;
        var password = new char[secure.Length];
        var plain = Marshal.SecureStringToGlobalAllocUnicode(secure);
        try { Marshal.Copy(plain, password, 0, password.Length); }
        finally { Marshal.ZeroFreeGlobalAllocUnicode(plain); }
        try { await _model.SavePasswordAsync(password); }
        finally { CryptographicOperations.ZeroMemory(MemoryMarshal.AsBytes(password.AsSpan())); }
    }
}
