#pragma once
#include <windows.h>

// LogonUI must never crash because of this DLL: no exceptions, and every allocation is checked.

extern volatile LONG g_objects;  // Live COM objects; the DLL may unload at zero.

class Lock {
public:
    explicit Lock(SRWLOCK& lock) noexcept : lock_(lock) { AcquireSRWLockExclusive(&lock_); }
    ~Lock() { ReleaseSRWLockExclusive(&lock_); }
    Lock(const Lock&) = delete;
    Lock& operator=(const Lock&) = delete;

private:
    SRWLOCK& lock_;
};

class Handle {
public:
    Handle() noexcept = default;
    explicit Handle(HANDLE h) noexcept : h_(h == INVALID_HANDLE_VALUE ? nullptr : h) {}
    ~Handle() { Reset(); }
    Handle(const Handle&) = delete;
    Handle& operator=(const Handle&) = delete;

    void Reset(HANDLE h = nullptr) noexcept {
        if (h_) CloseHandle(h_);
        h_ = h == INVALID_HANDLE_VALUE ? nullptr : h;
    }
    HANDLE Get() const noexcept { return h_; }
    explicit operator bool() const noexcept { return h_ != nullptr; }

private:
    HANDLE h_ = nullptr;
};

/// Reference counting shared by the COM classes here.
template <class Self>
class RefCounted {
public:
    ULONG AddRefImpl() noexcept { return static_cast<ULONG>(InterlockedIncrement(&refs_)); }
    ULONG ReleaseImpl() noexcept {
        const LONG left = InterlockedDecrement(&refs_);
        if (left == 0) delete static_cast<Self*>(this);
        return static_cast<ULONG>(left);
    }

protected:
    RefCounted() noexcept { InterlockedIncrement(&g_objects); }
    ~RefCounted() { InterlockedDecrement(&g_objects); }

private:
    volatile LONG refs_ = 1;
};
