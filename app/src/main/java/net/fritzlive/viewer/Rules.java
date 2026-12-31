package net.fritzlive.viewer;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

final class Rules {
    private Rules() {}
    static final class Rule {
        final String name, kind;
        final Pattern rx;
        Rule(String name, String rx, String kind) {
            this.name = name; this.kind = kind; this.rx = Pattern.compile(rx);
        }
    }

    private static Rule domains(String name, String kind, String list) {
        StringBuilder rx = new StringBuilder("(?i)(?:^|[.])(?:");
        boolean first = true;
        for (String domain : list.split(" ")) {
            if (!first) rx.append('|');
            first = false;
            rx.append(Pattern.quote(domain));
        }
        return new Rule(name, rx.append(")[.]?$").toString(), kind);
    }

    static final Rule[] CATS = {
        // First match wins: classify function-specific endpoints before provider rules.
        domains("iCloud Privat-Relay (Endpunkt)", "Umgehung", "mask.apple-dns.net mask.icloud.com mask-h2.icloud.com mask-api.icloud.com apple-native-relay.apple.com"),
        domains("VPN/DoH (Endpunkt)", "Umgehung", "cloudflare-dns.com dns.google nextdns.io quad9.net nordvpn.com protonvpn.com expressvpn.com windscribe.com hide.me mullvad.net tailscale.com wireguard.com"),
        domains("Roblox-Sprachdienst", "Messenger", "voice.roblox.com"),
        domains("Roblox-Analytics", "Werbung", "tracing.roblox.com ephemeralcounters.api.roblox.com"),
        domains("Prime Video Analytics", "Werbung", "global.wetfs.insights.video.a2z.com"),
        domains("Werbung/Analytics", "Werbung", "adnxs.com adgrx.com omnitagjs.com s2.paa-reporting-advertising.amazon adtelligent.com 3lift.com tps.dv.tech flashtalking.com adtrafficquality.google onetag-sys.com 1rx.io app-analytics-services.com dynatrace.com firebaselogging-pa.googleapis.com abtest-va-sg.data.mioffice.cn toblog.tobsnssdk.com"),
        new Rule("Werbung/Tracking", "doubleclick|googlesyndication|googleadservices|adservice[.]google|app-measurement|adjust[.]com|appsflyer|criteo|taboola|outbrain|scorecardresearch|adsrvr|rubiconproject|pubmatic|smartadserver|analytics[.]tiktok|business-api[.]tiktok|ads[.]tiktok|log[.]byteoversea|unityads|ads[.]unity|applovin|ironsrc|vungle|chartboost|inmobi|admob|adcolony|startapp|kochava|singular[.]net|pangle|mopub|crashlytics", "Werbung"),
        domains("Prime Video", "Streaming", "atv-ps-eu.amazon.de pv-cdn.net aiv-cdn.net aiv-delivery.net primevideo.com prime-video.amazon.dev amazonvideo.com"),
        domains("BytePlus VOD", "Streaming", "byteplusvod.com"),
        domains("HD+ / Podcast", "Streaming", "hd-plus-cloud.de feeds.acast.com"),
        domains("Apple Music/TV", "Streaming", "music.apple.com tv.apple.com"),
        domains("WhatsApp", "Messenger", "whatsapp.com whatsapp.net wa.me"),
        domains("Signal", "Messenger", "signal.org signal.art"),
        domains("Teams", "Messenger", "teams.microsoft.com teams.cloud.microsoft"),
        domains("E-Mail", "Messenger", "imap.gmail.com smtp.gmail.com mail.google.com outlook.office365.com outlook.live.com app.tuta.com"),
        domains("RCS / Mobilfunk-Kommunikation", "Messenger", "rcs.telephony.goog epdg.epc.mnc001.mcc262.pub.3gppnetwork.org"),
        domains("Messenger", "Messenger", "messenger.com discord.com discordapp.com discordapp.net telegram.org t.me telegram.me cdn-telegram.org"),
        domains("Apple Karten-CDN", "Cloud", "apple.map.fastly.net"),
        domains("Apple-Systemdienste", "System", "apple.com icloud.com apple-dns.net aaplimg.com cdn-apple.com mzstatic.com push-apple.com.akadns.net ls-apple.com.akadns.net itunes-apple.com.akadns.net origin-apple.com.akadns.net"),
        domains("Android / Google Play / Push", "System", "android.googleapis.com android.clients.google.com android.apis.google.com connectivitycheck.gstatic.com mtalk.google.com play.googleapis.com play-fe.googleapis.com play-lh.googleusercontent.com playstoregatewayadapter-pa.googleapis.com prod-lt-playstoregatewayadapter-pa.googleapis.com spot-pa.googleapis.com oauthaccountmanager.googleapis.com"),
        domains("Microsoft System / Diagnose", "System", "windowsupdate.com update.microsoft.com msftconnecttest.com data.microsoft.com smartscreen.microsoft.com ecs.office.com do.dsp.mp.microsoft.com defender.microsoft.com edge.microsoft.com"),
        domains("Firefox System / Diagnose", "System", "aus5.mozilla.org incoming.telemetry.mozilla.org firefox.settings.services.mozilla.com content-signature-2.cdn.mozilla.net"),
        domains("Geräte-Systemdienste", "System", "samsungcloudsolution.net samsungosp.com weatherapi.intl.xiaomi.com resolver.msg.global.xiaomi.net sgepodownload.mediatek.com pool.ntp.org"),
        domains("Cloud / Infrastruktur", "Cloud", "duckdns.org ip-api.com nominatim.openstreetmap.org akamai.net akamaiedge.net cloudfront.net fastly.net amazonaws.com sharepoint.com officeapps.live.com microsoftonline.com accounts.google.com login.live.com lencr.org digicert.com filters.adtidy.org firebaseremoteconfig.googleapis.com firebaseremoteconfigrealtime.googleapis.com api.revenuecat.com"),
        domains("Shopping", "Shopping", "www.amazon.de www.amazon.com"),
        domains("News / Web", "Seite", "www.google.com news.google.com news.google.de www.bing.com duckduckgo.com spiegel.de mittelbayerische.de regensburg.de polizei.bayern.de lebensmittelwarnung.de wochenblatt.de t3n.de winfuture.de fetchrss.com"),
        domains("Smart-Home", "Smart-Home", "tuya.com shelly.cloud meross.com ring.com philips-hue.com roborock.com"),
        domains("Erwachseneninhalte (heuristisch)", "BPjM", "onlyfans.com fansly.com chaturbate.com pornhub.com xvideos.com xhamster.com xnxx.com redtube.com youporn.com livejasmin.com stripchat.com bongacams.com cam4.com brazzers.com realitykings.com mofos.com bangbros.com naughtyamerica.com adultfriendfinder.com fetlife.com"),
        domains("Glücksspiel (heuristisch)", "BPjM", "bet365.com 1xbet.com casino.com"),
        new Rule("Roblox", "roblox|rbxcdn|rbxinfra|rbxtrk|rbx[.]com", "Spiel"),
        new Rule("Minecraft", "minecraft|mojang|aternos[.]org|hypixel[.]net|curseforge[.]com|optifine[.]net", "Spiel"),
        new Rule("Fortnite/Epic", "epicgames|fortnite|unrealengine|easyanticheat|eac-cdn|epicgamescdn", "Spiel"),
        new Rule("Brawl Stars", "brawlstars|brawlstarsgame", "Spiel"),
        new Rule("Supercell (Clash, Hay Day, ...)", "supercell|seeurlpcl|clashroyale|clashofclans|clash[.]com|clashmini|boombeach|hayday|haydaygame|squadbusters|(^|[.])mo[.]co$", "Spiel"),
        new Rule("Steam", "steampowered|steamcommunity|steamstatic|steamcontent|steamserver|steamusercontent|steam-chat|valvesoftware|dota2", "Spiel"),
        new Rule("PlayStation", "playstation|sonyentertainmentnetwork|sie-", "Spiel"),
        new Rule("Xbox", "xboxlive|xbox[.]com|xboxservices", "Spiel"),
        new Rule("Nintendo", "nintendo", "Spiel"),
        new Rule("Riot Games", "riotgames|leagueoflegends|valorant|riotcdn|pvp[.]net", "Spiel"),
        new Rule("Blizzard", "blizzard|battle[.]net|blzddist|blzstatic", "Spiel"),
        new Rule("EA", "(^|[.])ea[.]com$|(^|[.])origin[.]com$|easports[.]com", "Spiel"),
        new Rule("Ubisoft", "ubisoft|(^|[.])ubi[.]com$|uplay", "Spiel"),
        new Rule("Call of Duty/Activision", "activision|callofduty|demonware", "Spiel"),
        new Rule("Pokemon GO/Niantic", "nianticlabs|nianticworld|pokemon", "Spiel"),
        new Rule("Garena/Free Fire", "garena|freefiremobile", "Spiel"),
        new Rule("King (Candy Crush)", "(^|[.])king[.]com$|midasplayer", "Spiel"),
        new Rule("Genshin/HoYoverse", "hoyoverse|mihoyo|genshin", "Spiel"),
        new Rule("PUBG/Krafton", "pubgmobile|krafton|proximabeta", "Spiel"),
        new Rule("Netflix", "netflix|nflx|(^|[.])fast[.]com$", "Streaming"),
        new Rule("YouTube", "youtube|youtu[.]be|googlevideo|ytimg|youtube-nocookie|youtubei|ggpht[.]com|ytstatic", "Streaming"),
        new Rule("Spotify", "spotify|scdn[.]co|spoti[.]fi|pscdn[.]co|spotifycdn|spotilocal", "Streaming"),
        new Rule("Disney+", "disneyplus|disney-plus|disney[.]com|dssott|bamgrid|disneystreaming|hotstar", "Streaming"),
        new Rule("DAZN/Sky/Joyn/Mediatheken", "dazn|skycdn|sky[.]com|sky[.]de|joyn|rtlnow|tvnow|rtlplus|zattoo|waipu|ardmediathek|zdf[.]de|paramountplus|wowtv", "Streaming"),
        new Rule("Twitch", "twitch|ttvnw|jtvnw", "Streaming"),
        new Rule("SoundCloud", "soundcloud|sndcdn", "Streaming"),
        new Rule("Deezer", "deezer|dzcdn", "Streaming"),
        new Rule("Tidal/Amazon Music", "tidal[.]com|tidalhifi|music[.]amazon|amazonmusic", "Streaming"),
        new Rule("Crunchyroll/Vimeo/Plex", "crunchyroll|vimeo|plex[.]tv|plex[.]direct", "Streaming"),
        new Rule("TikTok", "tiktok|byteoversea|byteglb|ibytedtos|ibyteimg|muscdn|musical[.]ly|snssdk|bytecdn|bytedance|ttwstatic|ttlivecdn|byted[.]org|bytegecko", "Social"),
        new Rule("Instagram", "instagram|cdninstagram|instagr[.]am|(^|[.])ig[.]me$|igcdn", "Social"),
        new Rule("Facebook/Meta", "facebook|(^|[.])fb[.]com$|(^|[.])fb[.]me$|fbsbx|(^|[.])meta[.]com$|oculus", "Social"),
        new Rule("Instagram/Facebook-CDN", "fbcdn|facebook[.]net", "Social"),
        new Rule("Threads", "threads[.]net|threads[.]com", "Social"),
        new Rule("Snapchat", "snapchat|sc-cdn[.]net|snap[.]com|snapkit|sc-static[.]net|feelinsonice", "Social"),
        new Rule("Reddit", "reddit|redd[.]it|redditmedia|redditstatic", "Social"),
        new Rule("X/Twitter", "twimg|twitter[.]com|(^|[.])x[.]com$|(^|[.])t[.]co$|twttr", "Social"),
        new Rule("Pinterest", "pinterest|pinimg", "Social"),
        new Rule("LinkedIn/BeReal", "linkedin|licdn|bereal", "Social"),
        domains("Link-Kuerzer/Weiterleitung", "Weiterleitung", "bit.ly bitly.com tinyurl.com goo.gl ow.ly is.gd v.gd buff.ly rebrand.ly cutt.ly shorturl.at rb.gy t.ly tiny.cc linktr.ee lnkd.in adf.ly shorte.st"),
    };

    static final Rule[] HINTS = {
        new Rule("Apple iPhone", "(^|[.])iphone|push[.]apple|iphone", ""),
        new Rule("Apple iPad", "ipad", ""),
        new Rule("Apple Gerät", "apple[.]com|icloud|mzstatic|apple-dns|aaplimg|gsp-ssl", ""),
        new Rule("Android/Google", "googleapis|gstatic|gvt1|android[.]clients|play[.]google|googleusercontent|android[.]com", ""),
        new Rule("Windows", "windowsupdate|msftconnecttest|microsoft[.]com|msedge|live[.]com|office[.]net|msftncsi", ""),
        new Rule("Samsung TV", "samsungotn|samsungacr|samsungcloud|samsungcloudsolution", ""),
        new Rule("LG TV", "lgtvsdp|lgsmartad|lgappstv", ""),
        new Rule("Roku/Fire TV", "roku[.]com|fireos|amazonvideo", ""),
        new Rule("Amazon Echo", "alexa|device-metrics-us|amazon[.]com", ""),
        new Rule("Chromecast/Google TV", "chromecast|googletv|androidtv", ""),
        new Rule("Drucker", "hp[.]com|epson|canon|brother", ""),
        new Rule("Smart-Home", "tuya|espressif|shelly|meross|ring[.]com|philips-hue|ikea", ""),
        new Rule("Linux", "ubuntu[.]com|linuxmint|debian[.]org|snapcraft", ""),
    };

    static final Map<String, String> OUI = new HashMap<>();
    static {
        OUI.put("3c:22:fb", "Apple");
        OUI.put("a4:83:e7", "Apple");
        OUI.put("f0:18:98", "Apple");
        OUI.put("dc:a6:32", "Raspberry Pi");
        OUI.put("b8:27:eb", "Raspberry Pi");
        OUI.put("00:1a:11", "Google");
        OUI.put("f4:f5:d8", "Google");
        OUI.put("50:c7:bf", "TP-Link");
        OUI.put("cc:2d:e0", "MikroTik");
        OUI.put("3c:a6:2f", "AVM (Fritz)");
        OUI.put("c8:0e:14", "AVM (Fritz)");
        OUI.put("34:31:c4", "AVM (Fritz)");
        OUI.put("44:4e:6d", "AVM (Fritz)");
        OUI.put("fc:b0:c4", "Espressif");
        OUI.put("24:6f:28", "Espressif");
        OUI.put("30:ae:a4", "Espressif");
        OUI.put("68:37:e9", "Amazon");
        OUI.put("fc:65:de", "Amazon");
        OUI.put("44:65:0d", "Amazon");
        OUI.put("00:16:32", "Samsung");
        OUI.put("8c:79:f5", "Samsung");
        OUI.put("00:e0:91", "LG");
        OUI.put("a8:23:fe", "LG");
        OUI.put("18:b4:30", "Nest");
        OUI.put("00:50:f2", "Microsoft");
        OUI.put("7c:1e:52", "Microsoft");
        OUI.put("28:18:78", "Microsoft");
        OUI.put("b0:be:76", "TP-Link");
        OUI.put("d8:3a:dd", "Raspberry Pi");
    }
}
