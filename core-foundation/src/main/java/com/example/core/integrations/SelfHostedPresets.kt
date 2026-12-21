package com.example.core.integrations

enum class SelfHostedCategory(val id: String, val label: String) {
    ALL("all", "All"),
    MEDIA("media", "Media"),
    CLOUD("cloud", "Cloud"),
    INFRA("infra", "Infra"),
    HOME("home", "Home"),
    ARR("arr", "*arr")
}

enum class SelfHostedRoute(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LAN("lan", "LAN"),
    TAILNET("tailnet", "Tailnet"),
    WIREGUARD("wireguard", "WireGuard");

    fun resolveHost(lan: String, tailnet: String, wg: String): String = when (this) {
        LAN -> lan.trim().ifBlank { tailnet.trim().ifBlank { wg.trim() } }
        TAILNET -> tailnet.trim().ifBlank { wg.trim().ifBlank { lan.trim() } }
        WIREGUARD -> wg.trim().ifBlank { tailnet.trim().ifBlank { lan.trim() } }
        AUTO -> lan.trim().ifBlank { tailnet.trim().ifBlank { wg.trim() } }
    }

    companion object {
        fun fromId(id: String?): SelfHostedRoute = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class SelfHostedAltIpsConfig(
    val lanIp: String = "",
    val tailnetIp: String = "",
    val wireguardIp: String = "",
    val route: SelfHostedRoute = SelfHostedRoute.AUTO
) {
    fun resolveHost(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String =
        route.resolveHost(
            lan = lanIp.ifBlank { fallbackLan },
            tailnet = tailnetIp.ifBlank { fallbackTailnet },
            wg = wireguardIp.ifBlank { fallbackWg }
        )
}

data class SelfHostedPreset(
    val id: String,
    val name: String,
    val defaultPort: Int,
    val scheme: String = "http",
    val path: String = "",
    val category: SelfHostedCategory,
    val description: String
) {
    fun buildUrl(host: String): String {
        val clean = host.trim().removePrefix("http://").removePrefix("https://").substringBefore('/').substringBefore(':')
        val target = clean.ifBlank { "192.168.1.100" }
        val suffix = if (path.isBlank()) "" else if (path.startsWith("/")) path else "/$path"
        return "$scheme://$target:$defaultPort$suffix"
    }
}

object SelfHostedPresets {
    val CATALOG: List<SelfHostedPreset> = listOf(
        SelfHostedPreset("jellyfin", "Jellyfin", 8096, "http", "", SelfHostedCategory.MEDIA, "Media server"),
        SelfHostedPreset("navidrome", "Navidrome", 4533, "http", "", SelfHostedCategory.MEDIA, "Music server"),
        SelfHostedPreset("audiobookshelf", "Audiobookshelf", 13378, "http", "", SelfHostedCategory.MEDIA, "Audiobooks & podcasts"),
        SelfHostedPreset("nextcloud", "Nextcloud", 8080, "http", "", SelfHostedCategory.CLOUD, "Files & calendar"),
        SelfHostedPreset("immich", "Immich", 2283, "http", "", SelfHostedCategory.CLOUD, "Photos backup"),
        SelfHostedPreset("syncthing", "Syncthing", 8384, "http", "", SelfHostedCategory.CLOUD, "P2P file sync"),
        SelfHostedPreset("paperless", "Paperless-ngx", 8000, "http", "", SelfHostedCategory.CLOUD, "Document archive"),
        SelfHostedPreset("home_assistant", "Home Assistant", 8123, "http", "", SelfHostedCategory.HOME, "Smart home hub"),
        SelfHostedPreset("mealie", "Mealie", 9000, "http", "", SelfHostedCategory.HOME, "Recipes & planner"),
        SelfHostedPreset("vaultwarden", "Vaultwarden", 8000, "http", "", SelfHostedCategory.INFRA, "Bitwarden server"),
        SelfHostedPreset("portainer", "Portainer", 9000, "http", "", SelfHostedCategory.INFRA, "Docker UI"),
        SelfHostedPreset("proxmox", "Proxmox VE", 8006, "https", "", SelfHostedCategory.INFRA, "VM hypervisor"),
        SelfHostedPreset("gitea", "Gitea", 3000, "http", "", SelfHostedCategory.INFRA, "Self-hosted Git"),
        SelfHostedPreset("pihole", "Pi-hole", 80, "http", "/admin", SelfHostedCategory.INFRA, "DNS ad blocker"),
        SelfHostedPreset("adguard", "AdGuard Home", 3000, "http", "", SelfHostedCategory.INFRA, "DNS filtering"),
        SelfHostedPreset("uptime_kuma", "Uptime Kuma", 3001, "http", "", SelfHostedCategory.INFRA, "Status monitor"),
        SelfHostedPreset("grafana", "Grafana", 3000, "http", "", SelfHostedCategory.INFRA, "Metrics dashboards"),
        SelfHostedPreset("open_webui", "Open WebUI", 3000, "http", "", SelfHostedCategory.INFRA, "Local LLM UI"),
        SelfHostedPreset("sunshine", "Sunshine", 47990, "https", "", SelfHostedCategory.HOME, "Remote desktop host"),
        SelfHostedPreset("xpra", "Xpra HTML5", 14500, "http", "", SelfHostedCategory.INFRA, "HTML5 desktop & seamless apps"),
        SelfHostedPreset("selkies", "Selkies WebRTC", 8080, "http", "", SelfHostedCategory.INFRA, "WebRTC remote desktop"),
        SelfHostedPreset("nomachine_web", "NoMachine Web", 4443, "https", "", SelfHostedCategory.INFRA, "NoMachine Web Player"),
        SelfHostedPreset("qbittorrent", "qBittorrent", 8080, "http", "", SelfHostedCategory.ARR, "Torrent Web UI"),
        SelfHostedPreset("radarr", "Radarr", 7878, "http", "", SelfHostedCategory.ARR, "Movies manager"),
        SelfHostedPreset("sonarr", "Sonarr", 8989, "http", "", SelfHostedCategory.ARR, "TV series manager")
    )
}
