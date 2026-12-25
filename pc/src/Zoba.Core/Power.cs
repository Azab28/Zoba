namespace Zoba.Core;

/// <summary>What a phone can ask of Windows besides unlocking. Every call returns at once.</summary>
/// <exception cref="System.ComponentModel.Win32Exception">Windows did not take it.</exception>
public interface IPower
{
    /// <summary>Some computers have no kind of sleep that a program can start.</summary>
    bool CanSleep { get; }
    void Lock();
    void Sleep();
    /// <summary>Closes every program, whether or not its work is saved. The phone has asked about that.</summary>
    void ShutDown();
}
