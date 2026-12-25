using System.ComponentModel;
using System.Diagnostics;
using System.Runtime.InteropServices;
using Microsoft.Extensions.Logging;
using Microsoft.Win32.SafeHandles;
using Zoba.Core;

namespace Zoba.Service;

/// <summary>Locks this computer, puts it to sleep and shuts it down. Only SYSTEM may do all of that.</summary>
internal sealed partial class WindowsPower(ILogger<WindowsPower> logger) : IPower
{
    /// <summary>Time for the answer to reach the phone.</summary>
    private static readonly TimeSpan BeforeSleep = TimeSpan.FromSeconds(1);
    private static readonly TimeSpan ShutdownToolLimit = TimeSpan.FromSeconds(5);
    private const int ShutdownPrivilege = 19;
    /// <summary>What Windows says when nobody is signed in.</summary>
    private const int NoToken = 1008;
    private const uint NoWindow = 0x08000000;

    public bool CanSleep => IsPwrSuspendAllowed();

    /// <summary>For whoever is in front of a screen now, which may also be that of another computer, over Remote Desktop.</summary>
    public unsafe void Lock()
    {
        if (!WTSEnumerateSessions(0, 0, 1, out var sessions, out var count)) throw new Win32Exception();
        var (found, error) = (false, NoToken);
        try
        {
            foreach (var session in new ReadOnlySpan<Session>(sessions, count))
            {
                if (session.State != SessionState.Active) continue;
                if (!WTSQueryUserToken(session.Id, out var token))
                {
                    error = Marshal.GetLastPInvokeError();
                    continue;
                }
                using (token) StartLocking(token);
                found = true;
            }
            if (!found) throw new Win32Exception(error);
        }
        finally { WTSFreeMemory(sessions); }
    }

    /// <summary>
    /// Windows takes this only from a program on the desktop, where a service has none. So Windows' own tool is
    /// started there, as the person who is signed in.
    /// </summary>
    private static unsafe void StartLocking(SafeAccessTokenHandle token)
    {
        fixed (char* desktop = @"winsta0\default")
        // Windows may write into this one.
        fixed (char* command = "rundll32.exe user32.dll,LockWorkStation\0".ToCharArray())
        {
            var startup = new StartupInfo { Size = sizeof(StartupInfo), Desktop = desktop };
            var tool = Path.Combine(Environment.SystemDirectory, "rundll32.exe");
            if (!CreateProcessAsUser(token, tool, command, 0, 0, false, NoWindow, 0, Environment.SystemDirectory, startup, out var started))
                throw new Win32Exception();
            CloseHandle(started.Process);
            CloseHandle(started.Thread);
        }
    }

    public void Sleep() => Task.Run(async () =>
    {
        await Task.Delay(BeforeSleep);
        RtlAdjustPrivilege(ShutdownPrivilege, enable: true, onlyThisThread: false, out _);
        // Returns when the computer is awake again.
        if (!SetSuspendState(hibernate: false, force: false, noWakeEvents: false))
            logger.LogWarning(new Win32Exception(), "Windows did not go to sleep.");
    });

    public void ShutDown()
    {
        // Never the half hibernation of Fast Startup, which leaves the network card deaf to the wake signal.
        using var tool = Process.Start(new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, "shutdown.exe"), "/s /f /t 0")
        {
            CreateNoWindow = true,
            UseShellExecute = false,
        })!;
        if (tool.WaitForExit(ShutdownToolLimit) && tool.ExitCode != 0) throw new Win32Exception(tool.ExitCode);
    }

    private enum SessionState { Active }

    [StructLayout(LayoutKind.Sequential)]
    private unsafe struct Session
    {
        public uint Id;
        public char* Station;
        public SessionState State;
    }

    [StructLayout(LayoutKind.Sequential)]
    private unsafe struct StartupInfo
    {
        public int Size;
        public char* Reserved, Desktop, Title;
        public int X, Y, Width, Height, Columns, Rows, Color, Flags;
        public short Show, ReservedSize;
        public nint ReservedData, Input, Output, Error;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct ProcessInformation
    {
        public nint Process, Thread;
        public int ProcessId, ThreadId;
    }

    [LibraryImport("wtsapi32.dll", EntryPoint = "WTSEnumerateSessionsW", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static unsafe partial bool WTSEnumerateSessions(nint server, uint reserved, uint version, out Session* sessions, out int count);

    [LibraryImport("wtsapi32.dll")]
    private static unsafe partial void WTSFreeMemory(void* memory);

    [LibraryImport("wtsapi32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static partial bool WTSQueryUserToken(uint session, out SafeAccessTokenHandle token);

    [LibraryImport("advapi32.dll", EntryPoint = "CreateProcessAsUserW", SetLastError = true, StringMarshalling = StringMarshalling.Utf16)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static unsafe partial bool CreateProcessAsUser(
        SafeAccessTokenHandle token, string program, char* command, nint processAttributes, nint threadAttributes,
        [MarshalAs(UnmanagedType.Bool)] bool inheritHandles, uint flags, nint environment, string folder,
        in StartupInfo startup, out ProcessInformation started);

    [LibraryImport("kernel32.dll")]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static partial bool CloseHandle(nint handle);

    [LibraryImport("powrprof.dll")]
    [return: MarshalAs(UnmanagedType.U1)]
    private static partial bool IsPwrSuspendAllowed();

    [LibraryImport("powrprof.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.U1)]
    private static partial bool SetSuspendState(
        [MarshalAs(UnmanagedType.U1)] bool hibernate, [MarshalAs(UnmanagedType.U1)] bool force,
        [MarshalAs(UnmanagedType.U1)] bool noWakeEvents);

    [LibraryImport("ntdll.dll")]
    private static partial int RtlAdjustPrivilege(
        int privilege, [MarshalAs(UnmanagedType.U1)] bool enable, [MarshalAs(UnmanagedType.U1)] bool onlyThisThread,
        [MarshalAs(UnmanagedType.U1)] out bool before);
}
