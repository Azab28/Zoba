using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;

namespace Zoba.Core;

/// <summary>Where this computer is on the home network, and the card that Wake-on-LAN has to reach.</summary>
/// <param name="Mac">Twelve hexadecimal digits.</param>
public sealed record HomeAddress(IPAddress Ip, string Mac, bool IsWired = true)
{
    /// <summary>The card with a router behind it, wired before wireless. Virtual cards have no router.</summary>
    public static HomeAddress? Find() => (
        from card in NetworkInterface.GetAllNetworkInterfaces()
        where card.OperationalStatus == OperationalStatus.Up
            && card.NetworkInterfaceType is NetworkInterfaceType.Ethernet or NetworkInterfaceType.Wireless80211
        let ip = card.GetIPProperties()
        where ip.GatewayAddresses.Any(gateway =>
            gateway.Address.AddressFamily == AddressFamily.InterNetwork && !gateway.Address.Equals(IPAddress.Any))
        let address = ip.UnicastAddresses.FirstOrDefault(own => own.Address.AddressFamily == AddressFamily.InterNetwork)
        where address is not null && card.GetPhysicalAddress().GetAddressBytes().Length == 6
        let isWired = card.NetworkInterfaceType == NetworkInterfaceType.Ethernet
        orderby isWired descending
        select new HomeAddress(address.Address, card.GetPhysicalAddress().ToString(), isWired)).FirstOrDefault();
}
