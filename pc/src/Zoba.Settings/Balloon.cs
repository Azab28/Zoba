using System.Runtime.InteropServices;
using System.Windows.Interop;

namespace Zoba.Settings;

/// <summary>A message in the corner of the screen, from a program that has no window.</summary>
internal static class Balloon
{
    private const int Add = 0, Delete = 2;
    private const int HasMessage = 1, HasIcon = 2, HasTip = 4, HasText = 16;
    private const int LargeOwnIcon = 0x24;
    private const int Message = 0x8000, LeftButtonUp = 0x202, TextClicked = 0x405;

    /// <summary>The number that the compiler gives to the icon of a program.</summary>
    private const int IconOfThisProgram = 32512;

    /// <param name="stays">How long its icon stays beside the clock. Windows hides the text after some seconds.</param>
    /// <returns>Whether somebody clicked on the text or the icon.</returns>
    public static async Task<bool> ShowAsync(string title, string text, TimeSpan stays)
    {
        var clicked = new TaskCompletionSource();
        using var window = new HwndSource(new HwndSourceParameters("Zoba PC") { WindowStyle = 0 });
        window.AddHook((IntPtr _, int message, IntPtr _, IntPtr what, ref bool _) =>
        {
            if (message == Message && what is LeftButtonUp or TextClicked) clicked.TrySetResult();
            return 0;
        });
        var icon = LoadIcon(GetModuleHandle(null), IconOfThisProgram);
        var data = new Data
        {
            Size = Marshal.SizeOf<Data>(), Window = window.Handle, Flags = HasMessage | HasIcon | HasTip | HasText, Message = Message,
            Icon = icon, Tip = title, Title = title, Text = text, TextFlags = LargeOwnIcon, TextIcon = icon,
        };
        if (!Shell_NotifyIcon(Add, ref data)) return false;
        await Task.WhenAny(clicked.Task, Task.Delay(stays));
        Shell_NotifyIcon(Delete, ref data);
        return clicked.Task.IsCompleted;
    }

    /// <summary>NOTIFYICONDATA.</summary>
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct Data
    {
        public int Size;
        public IntPtr Window;
        public int Id;
        public int Flags;
        public int Message;
        public IntPtr Icon;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 128)] public string Tip;
        public int State;
        public int StateMask;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 256)] public string Text;
        public int Version;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 64)] public string Title;
        public int TextFlags;
        public Guid Item;
        public IntPtr TextIcon;
    }

    [DllImport("shell32", CharSet = CharSet.Unicode)]
    private static extern bool Shell_NotifyIcon(int what, ref Data data);

    [DllImport("user32", EntryPoint = "LoadIconW")]
    private static extern IntPtr LoadIcon(IntPtr module, IntPtr name);

    [DllImport("kernel32", CharSet = CharSet.Unicode)]
    private static extern IntPtr GetModuleHandle(string? name);
}
