using System.Buffers.Text;
using System.Security.Cryptography;

namespace Zoba.Core;

/// <summary>A phone that may unlock this computer. The keys are public; the private halves never leave the phone.</summary>
/// <param name="Id">Random and only told to the phone, so knowing it is enough to ask for the state.</param>
/// <param name="TapKey">Signs unlocks without a fingerprint.</param>
/// <param name="FingerKey">Its private half only works after a fingerprint. Null when the phone has none enrolled.</param>
public sealed record Phone(
    string Id, string Name, byte[] TapKey, byte[]? FingerKey, DateTimeOffset PairedAt, DateTimeOffset? LastUsed = null);

public sealed class PhoneBook
{
    private const string Name = "Phones";
    private const int MaxNameLength = 60;
    private readonly ISecretStore _secrets;
    private readonly Lock _gate = new();
    private List<Phone> _phones;

    public PhoneBook(ISecretStore secrets)
    {
        _secrets = secrets;
        _phones = secrets.Load(Name) is { } saved ? Frames.FromJson<List<Phone>>(saved) : [];
    }

    public IReadOnlyList<Phone> All
    {
        get { lock (_gate) return [.. _phones]; }
    }

    public Phone? Find(string id)
    {
        lock (_gate) return _phones.Find(phone => SameText(phone.Id, id));
    }

    /// <param name="replaces">The id this phone had before, when it is being paired again.</param>
    public Phone Add(string name, byte[] tapKey, byte[]? fingerKey, string replaces)
    {
        RequireP256(tapKey);
        if (fingerKey is not null) RequireP256(fingerKey);
        var phone = new Phone(
            Base64Url.EncodeToString(RandomNumberGenerator.GetBytes(16)),
            name.Length > MaxNameLength ? name[..MaxNameLength] : name, tapKey, fingerKey, DateTimeOffset.UtcNow);
        Change(phones => [.. phones.Where(old => !SameText(old.Id, replaces)), phone]);
        return phone;
    }

    public bool Remove(string id)
    {
        var known = Find(id) is not null;
        if (known) Change(phones => [.. phones.Where(phone => phone.Id != id)]);
        return known;
    }

    public void Used(string id) =>
        Change(phones => [.. phones.Select(phone => phone.Id == id ? phone with { LastUsed = DateTimeOffset.UtcNow } : phone)]);

    private void Change(Func<List<Phone>, List<Phone>> change)
    {
        lock (_gate)
        {
            var changed = change(_phones);
            _secrets.Save(Name, Frames.ToJson(changed));
            _phones = changed;
        }
    }

    private static bool SameText(string a, string b) => CryptographicOperations.FixedTimeEquals(
        System.Text.Encoding.UTF8.GetBytes(a), System.Text.Encoding.UTF8.GetBytes(b));

    private static void RequireP256(byte[] publicKey)
    {
        using var key = ECDsa.Create();
        try { key.ImportSubjectPublicKeyInfo(publicKey, out _); }
        catch (CryptographicException e) { throw new InvalidDataException("Not a public key.", e); }
        if (key.KeySize != 256) throw new InvalidDataException("Not a P-256 key.");
    }
}
