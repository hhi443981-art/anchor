package com.jimmyyung.anchor.vpn

/**
 * Addresses for the DNS-only tunnel.
 *
 * The interface address and the DNS address are different on purpose. Android assigns
 * the interface address to the tun device, and the kernel then delivers packets for that
 * address to the local stack. Nothing is listening there, so the VPN file descriptor
 * never sees them. Every lookup times out. Apps that already have a connection, such as
 * WhatsApp, keep working. A browser, which resolves a name for each new page, does not.
 *
 * The only routes are the DNS sentinels, so other traffic stays on the normal network.
 * Both address families stay allowed. A VpnService that never mentions a family blocks
 * that whole family, which would drop IPv6 when a phone rejects the IPv6 address.
 */
internal data class TunnelEndpoint(
    val interfaceAddress: String,
    val interfacePrefixLength: Int,
    val dnsAddress: String,
    val routePrefixLength: Int,
)

internal data class UpstreamResolver(
    val address: String,
    val timeoutMs: Int,
)

internal data class TunnelPlan(
    val ipv4: TunnelEndpoint,
    val ipv6: TunnelEndpoint,
    val allowIPv4: Boolean,
    val allowIPv6: Boolean,
    val upstream: List<UpstreamResolver>,
    val dnsWorkers: Int,
)

internal fun anchorTunnelPlan(): TunnelPlan = TunnelPlan(
    ipv4 = TunnelEndpoint(
        interfaceAddress = "10.1.10.2",
        interfacePrefixLength = 32,
        dnsAddress = "10.1.10.1",
        routePrefixLength = 32,
    ),
    ipv6 = TunnelEndpoint(
        interfaceAddress = "fd00:1:10::2",
        interfacePrefixLength = 128,
        dnsAddress = "fd00:1:10::1",
        routePrefixLength = 128,
    ),
    allowIPv4 = true,
    allowIPv6 = true,
    upstream = listOf(
        UpstreamResolver("1.1.1.1", 1_500),
        UpstreamResolver("8.8.8.8", 2_000),
    ),
    dnsWorkers = 16,
)
