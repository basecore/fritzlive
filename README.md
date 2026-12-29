<p align="center">
  <img src="docs/banner.svg" alt="FritzLive" width="100%">
</p>

<p align="center">
  <a href="https://github.com/basecore/fritzlive/releases/latest"><img src="https://img.shields.io/badge/Download-APK-69EAD2?style=for-the-badge&logo=android&logoColor=06231F&labelColor=0C151D" alt="APK herunterladen"></a>
</p>

<p align="center">
  <a href="https://github.com/basecore/fritzlive/releases/latest"><img src="https://img.shields.io/github/v/release/basecore/fritzlive?label=Release&color=69EAD2&labelColor=0C151D" alt="Release"></a>
  <a href="https://github.com/basecore/fritzlive/actions/workflows/apk.yml"><img src="https://github.com/basecore/fritzlive/actions/workflows/apk.yml/badge.svg" alt="Build"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-69EAD2?logo=android&logoColor=white&labelColor=0C151D" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Cloud-keine-69EAD2?labelColor=0C151D" alt="Keine Cloud">
  <img src="https://img.shields.io/badge/Sprache-Deutsch-69EAD2?labelColor=0C151D" alt="Deutsch">
  <img src="https://img.shields.io/github/last-commit/basecore/fritzlive?labelColor=0C151D&color=69EAD2" alt="Letzter Commit">
</p>

<p align="center">
  <img src="docs/screen-live.svg" alt="Live-Ansicht" width="230">
  <img src="docs/screen-domains.svg" alt="Domains" width="230">
  <img src="docs/screen-countries.svg" alt="Länder" width="230">
</p>
<p align="center"><sub>Illustrationen der App-Oberflächen mit Beispieldaten, keine echten Screenshots.</sub></p>

---

## Was ist FritzLive?

**FritzLive** zeigt, was in deinem Heimnetz passiert. Die App startet einen Mitschnitt auf der FRITZ!Box, wertet DNS, mDNS, DHCP und TLS-SNI direkt auf dem Handy aus und braucht keinen PC. Gedacht für eigene Geräte und Netze, in denen du mitschneiden darfst.

## Download und Installation

1. Öffne die [neueste Version](https://github.com/basecore/fritzlive/releases/latest) und lade `fritzlive-<Version>.apk` herunter.
2. Öffne die Datei. Android fragt gegebenenfalls, ob die Installation aus dieser Quelle erlaubt sein soll.
3. Optional: Prüfe die Datei mit `sha256sum -c SHA256SUMS.txt`.

Voraussetzung ist Android 8.0 oder neuer. Die APK ist debug-signiert. Schlägt ein Update fehl, deinstalliere die App einmal und installiere sie neu.

## Funktionen

| | Funktion |
|---|---|
| 📡 | Mitschnitt direkt auf der FRITZ!Box, standardmäßig auf `1-lan`, ohne PC |
| 📊 | Ereignisse, Domains, Geräte, Verlauf und Länder mit Suche und Filtern |
| 🗂️ | Kategorien für Streaming, Gaming, Social Media, Messenger, Werbung, System, Cloud, Shopping, Smart-Home und VPN/DoH |
| ✍️ | Eigene Domain-Kategorien per TXT-Import, auch für Subdomains |
| 💾 | CSV für Ereignisse, Domains und Verlauf, JSON für Geräte |
| 🔁 | Vordergrunddienst mit Stopp-Knopf und Neuanmeldung nach Abbruch |
| 🗺️ | Karte mit OpenStreetMap, optionale Ländererkennung |
| 🔐 | Passwort optional verschlüsselt im Android-Keystore |

## Unterstützte FRITZ!Boxen

FritzLive nutzt den Paketmitschnitt der FRITZ!Box (`capture_notimeout`). Diese Seite erreichst du in der Box unter *Hilfe und Info → FRITZ!Box Support → Paketmitschnitt*. AVM beschreibt den Mitschnitt in der Wissensdatenbank für einzelne Modelle; ein vollständiges, von AVM veröffentlichtes Kompatibilitätsverzeichnis für alle Modelle gibt es nicht. Welche Schnittstellen eine Box anbietet, hängt vom Modell und von der FRITZ!OS-Version ab.

| FRITZ!Box | Paketmitschnitt laut AVM-Wissensdatenbank | Mit FritzLive bestätigt |
|---|---|---|
| 7590 | LAN und Internet | Rückmeldung steht aus |
| 7490 | LAN und Internet | Rückmeldung steht aus |
| 6490 Cable | Internet | Rückmeldung steht aus |

Hinweise zur Tabelle:

- Die Spalte „Mit FritzLive bestätigt“ wird erst gefüllt, wenn jemand den Mitschnitt mit der App auf dem Modell getestet hat. Bisher ist kein Modell eingetragen.
- `1-lan` ist die Voreinstellung. Andere gängige Schnittstellen sind je nach Modell unter anderem `lan`, `wan`, `guest` sowie WLAN-Schnittstellen wie `ath0` und `ath1`. Die genaue Liste zeigt deine Box im Paketmitschnitt.
- Du hast ein anderes Modell getestet? Schreib an [basecore@gmx.de](mailto:basecore@gmx.de) mit Modell, FRITZ!OS-Version und der Schnittstelle, auf der Ereignisse erschienen sind.

## Anmeldung und Mitschnitt

Die App meldet sich mit dem Box-Passwort an, optional mit Benutzername. Das Konto braucht das Recht, Einstellungen zu ändern. Danach startet der Mitschnitt, und ein Vordergrunddienst hält ihn aktiv. Gerätenamen aus der FRITZ!Box lassen sich lokal überschreiben, etwa „Wohnzimmer-TV“ statt einer MAC-Adresse.

## Eigene Kategorien

Unter **Box → Manuelle Domain-Kategorien → TXT importieren** wählst du eine UTF-8-Datei:

```text
# Pro Zeile: Domain;Kategorie
video.example.org;Schule
radio.example.net;Lokalradio
```

Regeln gelten auch für Subdomains, die genaueste Domain gewinnt. Maximal 128 KiB und 2.000 Domains. Der Import ersetzt die Liste nur nach erfolgreicher Prüfung.

## Grenzen

- Kategorien belegen keine Seiteninhalte und keine aktive App-Nutzung.
- Domain-Traffic ist wegen gemeinsamer CDN-Adressen eine Schätzung.
- Das Zielland beschreibt die Ziel-IP, nicht den Sitz des Anbieters.
- Der Marker „BPjM-sensibel“ ist eine Heuristik, keine amtliche Indizierung.
- Nur für eigene Geräte oder mit ausdrücklicher Erlaubnis verwenden.

## Datenschutz

Die Auswertung läuft lokal auf dem Handy. Es gibt keinen eigenen Server und keine Konten. Optional sendet die Ländererkennung öffentliche Ziel-IPs an `api.country.is`; das lässt sich unter „Box“ abschalten. Die Karte lädt Kacheln von OpenStreetMap. Das Box-Passwort wird nur gespeichert, wenn du es willst, und liegt dann im Android-Keystore. Details: [PRIVACY.md](PRIVACY.md).

## Version und Kontakt

Die Version trägt das Erstellungsdatum (`JJJJ.MM.TT`), bei mehreren Veröffentlichungen am selben Tag mit laufender Nummer, aktuell **2026.12.29.2**. Neue Releases entstehen, indem `release/VERSION` geändert wird; ein Workflow baut die APK, setzt den Tag `v<Version>` und veröffentlicht sie.

Entwickelt von **Sebastian Rößer** mit KI-Unterstützung. Kontakt: [basecore@gmx.de](mailto:basecore@gmx.de). Projekt: [github.com/basecore/fritzlive](https://github.com/basecore/fritzlive).

Inoffizielle App, nicht mit AVM verbunden und nicht von AVM autorisiert. FRITZ!Box ist eine Marke der AVM GmbH.
