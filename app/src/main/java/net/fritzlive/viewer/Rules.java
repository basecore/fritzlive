package net.fritzlive.viewer;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

final class Rules {
    private Rules() {}

    static final class Rule {
        final String name, kind;
        final Pattern rx;
        Rule(String name, String rx, String kind) { this.name = name; this.kind = kind; this.rx = Pattern.compile(rx); }
    }

    static final Rule[] CATS = {
        new Rule("BPjM-sensibel", "porn|xxx|onlyfans|fansly|chaturbate|pornhub|xvideos|xhamster|xnxx|redtube|youporn|livejasmin|stripchat|bongacams|cam4|brazzers|realitykings|mofos|bangbros|naughtyamerica|erotic|adultfriendfinder|fetlife|kink", "BPjM"),
        new Rule("Werbung/Tracking", "doubleclick|googlesyndication|googleadservices|adservice\\.google|app-measurement|adjust\\.com|appsflyer|criteo|taboola|outbrain|scorecardresearch|adsrvr|rubiconproject|pubmatic|smartadserver|graph\\.facebook\\.com|analytics\\.tiktok|business-api\\.tiktok|ads\\.tiktok|log\\.byteoversea|unityads|ads\\.unity|applovin|ironsrc|vungle|chartboost|inmobi|admob|adcolony|startapp|kochava|singular\\.net|pangle|mopub|crashlytics", "Werbung"),
        new Rule("Roblox", "roblox|rbxcdn|rbxinfra|rbxtrk|rbx\\.com", "Spiel"),
        new Rule("Minecraft", "minecraft|mojang|aternos\\.org|hypixel\\.net|curseforge\\.com|optifine\\.net", "Spiel"),
        new Rule("Fortnite/Epic", "epicgames|fortnite|unrealengine|easyanticheat|eac-cdn|epicgamescdn", "Spiel"),
        new Rule("Brawl Stars", "brawlstars|brawlstarsgame", "Spiel"),
        new Rule("Supercell (Clash, Hay Day, ...)", "supercell|seeurlpcl|clashroyale|clashofclans|clash\\.com|clashmini|boombeach|hayday|haydaygame|squadbusters|(^|\\.)mo\\.co$", "Spiel"),
        new Rule("Steam", "steampowered|steamcommunity|steamstatic|steamcontent|steamserver|steamusercontent|steam-chat|valvesoftware|dota2", "Spiel"),
        new Rule("PlayStation", "playstation|sonyentertainmentnetwork|sie-", "Spiel"),
        new Rule("Xbox", "xboxlive|xbox\\.com|xboxservices", "Spiel"),
        new Rule("Nintendo", "nintendo", "Spiel"),
        new Rule("Riot Games", "riotgames|leagueoflegends|valorant|riotcdn|pvp\\.net", "Spiel"),
        new Rule("Blizzard", "blizzard|battle\\.net|blzddist|blzstatic", "Spiel"),
        new Rule("EA", "(^|\\.)ea\\.com$|(^|\\.)origin\\.com$|easports\\.com", "Spiel"),
        new Rule("Ubisoft", "ubisoft|(^|\\.)ubi\\.com$|uplay", "Spiel"),
        new Rule("Call of Duty/Activision", "activision|callofduty|demonware", "Spiel"),
        new Rule("Pokemon GO/Niantic", "nianticlabs|nianticworld|pokemon", "Spiel"),
        new Rule("Garena/Free Fire", "garena|freefiremobile", "Spiel"),
        new Rule("King (Candy Crush)", "(^|\\.)king\\.com$|midasplayer", "Spiel"),
        new Rule("Genshin/HoYoverse", "hoyoverse|mihoyo|genshin", "Spiel"),
        new Rule("PUBG/Krafton", "pubgmobile|krafton|proximabeta", "Spiel"),
        new Rule("Netflix", "netflix|nflx|(^|\\.)fast\\.com$", "Streaming"),
        new Rule("YouTube", "youtube|youtu\\.be|googlevideo|ytimg|youtube-nocookie|youtubei|ggpht\\.com|ytstatic", "Streaming"),
        new Rule("Spotify", "spotify|scdn\\.co|spoti\\.fi|pscdn\\.co|spotifycdn|spotilocal", "Streaming"),
        new Rule("Disney+", "disneyplus|disney-plus|disney\\.com|dssott|bamgrid|disneystreaming|hotstar", "Streaming"),
        new Rule("Prime Video", "primevideo|aiv-cdn|aiv-delivery|pv-cdn|amazonvideo|media-amazon", "Streaming"),
        new Rule("Apple Music/TV", "music\\.apple|itunes\\.apple|tv\\.apple|mzstatic.*video", "Streaming"),
        new Rule("DAZN/Sky/Joyn/Mediatheken", "dazn|skycdn|sky\\.com|sky\\.de|joyn|rtlnow|tvnow|rtlplus|zattoo|waipu|ardmediathek|zdf\\.de|paramountplus|wowtv", "Streaming"),
        new Rule("Twitch", "twitch|ttvnw|jtvnw", "Streaming"),
        new Rule("SoundCloud", "soundcloud|sndcdn", "Streaming"),
        new Rule("Deezer", "deezer|dzcdn", "Streaming"),
        new Rule("Tidal/Amazon Music", "tidal\\.com|tidalhifi|music\\.amazon|amazonmusic", "Streaming"),
        new Rule("Crunchyroll/Vimeo/Plex", "crunchyroll|vimeo|plex\\.tv|plex\\.direct", "Streaming"),
        new Rule("TikTok", "tiktok|byteoversea|byteglb|ibytedtos|ibyteimg|muscdn|musical\\.ly|snssdk|bytecdn|bytedance|ttwstatic|ttlivecdn|byted\\.org|bytegecko", "Social"),
        new Rule("Instagram", "instagram|cdninstagram|instagr\\.am|(^|\\.)ig\\.me$|igcdn", "Social"),
        new Rule("Facebook/Meta", "facebook|(^|\\.)fb\\.com$|(^|\\.)fb\\.me$|fbsbx|(^|\\.)meta\\.com$|oculus|messenger\\.com", "Social"),
        new Rule("Instagram/Facebook-CDN", "fbcdn|facebook\\.net", "Social"),
        new Rule("Threads", "threads\\.net|threads\\.com", "Social"),
        new Rule("WhatsApp", "whatsapp|wa\\.me", "Social"),
        new Rule("Snapchat", "snapchat|sc-cdn\\.net|snap\\.com|snapkit|sc-static\\.net|feelinsonice", "Social"),
        new Rule("Discord", "discord", "Social"),
        new Rule("Reddit", "reddit|redd\\.it|redditmedia|redditstatic", "Social"),
        new Rule("X/Twitter", "twimg|twitter\\.com|(^|\\.)x\\.com$|(^|\\.)t\\.co$|twttr", "Social"),
        new Rule("Pinterest", "pinterest|pinimg", "Social"),
        new Rule("Telegram", "telegram\\.org|(^|\\.)t\\.me$|telegram\\.me|tdesktop|cdn-telegram", "Social"),
        new Rule("LinkedIn/BeReal", "linkedin|licdn|bereal", "Social"),
        new Rule("Link-Kuerzer/Weiterleitung", "(^|\\.)(bit\\.ly|bitly\\.com|tinyurl\\.com|goo\\.gl|ow\\.ly|is\\.gd|v\\.gd|buff\\.ly|rebrand\\.ly|cutt\\.ly|shorturl\\.at|rb\\.gy|t\\.ly|tiny\\.cc|linktr\\.ee|lnkd\\.in|adf\\.ly|shorte\\.st)$", "Weiterleitung"),
        new Rule("Spam/Scam", "casino|bet365|1xbet|porn|xxx|dating|viagra|pharmacy", "Werbung"),
        new Rule("VPN/DoH", "cloudflare-dns|dns\\.google|nextdns|quad9|doh\\.|nordvpn|protonvpn|expressvpn|windscribe|hide\\.me|mullvad|tailscale|wireguard", "Umgehung"),
    };

    static final Rule[] HINTS = {
        new Rule("Apple iPhone", "(^|\\.)iphone|push\\.apple|iphone", ""),
        new Rule("Apple iPad", "ipad", ""),
        new Rule("Apple Gerät", "apple\\.com|icloud|mzstatic|apple-dns|aaplimg|gsp-ssl", ""),
        new Rule("Android/Google", "googleapis|gstatic|gvt1|android\\.clients|play\\.google|googleusercontent|android\\.com", ""),
        new Rule("Windows", "windowsupdate|msftconnecttest|microsoft\\.com|msedge|live\\.com|office\\.net|msftncsi", ""),
        new Rule("Samsung TV", "samsungotn|samsungacr|samsungcloud|samsungcloudsolution", ""),
        new Rule("LG TV", "lgtvsdp|lgsmartad|lgappstv", ""),
        new Rule("Roku/Fire TV", "roku\\.com|fireos|amazonvideo", ""),
        new Rule("Amazon Echo", "alexa|device-metrics-us|amazon\\.com", ""),
        new Rule("Chromecast/Google TV", "chromecast|googletv|androidtv", ""),
        new Rule("Drucker", "hp\\.com|epson|canon|brother", ""),
        new Rule("Smart-Home", "tuya|espressif|shelly|meross|ring\\.com|philips-hue|ikea", ""),
        new Rule("Linux", "ubuntu\\.com|linuxmint|debian\\.org|snapcraft", ""),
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
