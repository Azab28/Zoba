namespace Zoba.Core.Tests;

public class ProviderProtocolTests
{
    // provider/harness/Harness.cpp decodes these same bytes, so a change here must be made there too.
    private const string ReferenceFrame =
        "5A4F42410100020054000000130053002D0031002D0035002D00320031002D0031002D0032002D0033002D00310030003000310007" +
        "00440045004D004F002D00500043000400440065006D006F0008007000E400240020004306440645062906";

    [Fact]
    public async Task An_unlock_message_is_the_bytes_the_lock_screen_expects()
    {
        using var credential = new Credential("S-1-5-21-1-2-3-1001", "DEMO-PC", "Demo", "pä$ كلمة");
        var stream = new MemoryStream();
        await ProviderProtocol.WriteAsync(stream, ProviderMessage.Unlock, credential.Encode(), default);
        Assert.Equal(ReferenceFrame, Convert.ToHexString(stream.ToArray()));
    }
}
