<p align="center">
  <img src="docs/banner.svg" alt="FritzLive" width="100%">
</p>

<p align="center">
  <a href="https://github.com/basecore/fritzlive/releases/latest"><img src="https://img.shields.io/badge/Download-APK-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Download APK"></a>
</p>

<p align="center">
  <a href="https://github.com/basecore/fritzlive/releases/latest"><img src="https://img.shields.io/github/v/release/basecore/fritzlive?label=Release&color=C8102E" alt="Release"></a>
  <a href="https://github.com/basecore/fritzlive/actions/workflows/apk.yml"><img src="https://github.com/basecore/fritzlive/actions/workflows/apk.yml/badge.svg" alt="Build"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Cloud-keine-2E7D32" alt="No cloud">
  <img src="https://img.shields.io/badge/Languages-DE%20%7C%20EN%20%7C%20FR-C8102E" alt="Languages DE EN FR">
  <img src="https://img.shields.io/github/last-commit/basecore/fritzlive" alt="Last commit">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/FRITZ!Box-Capture-E2000F" alt="FRITZ!Box capture">
  <img src="https://img.shields.io/badge/DNS%20%7C%20DHCP%20%7C%20mDNS%20%7C%20TLS--SNI-live-1B5FBF" alt="DNS DHCP mDNS TLS-SNI">
  <img src="https://img.shields.io/badge/Export-CSV%20%7C%20JSON-6A1B9A" alt="CSV and JSON export">
  <img src="https://img.shields.io/badge/OpenStreetMap-Karte-2E7D32?logo=openstreetmap&logoColor=white" alt="OpenStreetMap">
</p>

<p align="center">
  <a href="#de"><img src="https://img.shields.io/badge/Deutsch-springen-C8102E?style=for-the-badge" alt="Deutsch"></a>
  <a href="#en"><img src="https://img.shields.io/badge/English-jump-C8102E?style=for-the-badge" alt="English"></a>
  <a href="#fr"><img src="https://img.shields.io/badge/Fran%C3%A7ais-acc%C3%A9der-C8102E?style=for-the-badge" alt="Français"></a>
</p>

<p align="center">
  <img src="docs/screen-live.svg" alt="Live" width="230">
  <img src="docs/screen-domains.svg" alt="Domains" width="230">
  <img src="docs/screen-countries.svg" alt="Länder" width="230">
</p>
<p align="center"><sub>Illustrationen der App-Oberflächen / illustrations of the app screens / illustrations de l’interface</sub></p>

---

<a id="de"></a>
## 🇩🇪 Deutsch

**FritzLive** zeigt, was in deinem Heimnetz passiert. Die App startet einen Mitschnitt auf der FRITZ!Box, wertet DNS, mDNS, DHCP und TLS-SNI direkt auf dem Handy aus und braucht keinen PC. Gedacht für eigene Geräte und Netze, in denen du mitschneiden darfst.

### Download und Installation

1. Öffne die [neueste Version](https://github.com/basecore/fritzlive/releases/latest) und lade `fritzlive-<Version>.apk` herunter.
2. Öffne die Datei. Android fragt gegebenenfalls, ob die Installation aus dieser Quelle erlaubt sein soll.
3. Optional: Prüfe die Datei mit `sha256sum -c SHA256SUMS.txt`.

Voraussetzung ist Android 8.0 oder neuer. Ist kein Release-Schlüssel hinterlegt, ist die APK debug-signiert.

### Funktionen

| | Funktion |
|---|---|
| 📡 | Mitschnitt direkt auf der FRITZ!Box, z. B. auf `1-lan`, ohne PC |
| 📊 | Ereignisse, Domains, Geräte, Verlauf und Länder mit Suche und Filtern |
| 🗂️ | Kategorien für Streaming, Gaming, Social Media, Messenger, Werbung, System, Cloud, Shopping, Smart-Home und VPN/DoH |
| ✍️ | Eigene Domain-Kategorien per TXT-Import, auch für Subdomains |
| 💾 | CSV für Ereignisse, Domains und Verlauf, JSON für Geräte |
| 🔁 | Vordergrunddienst mit Stopp-Knopf und Neuanmeldung nach Abbruch |
| 🗺️ | Kartenansicht mit OpenStreetMap, optionale Ländererkennung |
| 🔐 | Passwort optional im Android-Keystore |

### Anmeldung und Mitschnitt

Die App meldet sich mit dem Box-Passwort an, optional mit Benutzername. Das Konto braucht das Recht, Einstellungen zu ändern. Danach startet der Mitschnitt, und ein Vordergrunddienst hält ihn aktiv. Gerätenamen aus der FRITZ!Box lassen sich lokal überschreiben, etwa „Wohnzimmer-TV“ statt einer MAC-Adresse.

### Eigene Kategorien

Unter **Optionen → Manuelle Domain-Kategorien → TXT importieren** wählst du eine UTF-8-Datei:

```text
# Pro Zeile: Domain;Kategorie
video.example.org;Schule
radio.example.net;Lokalradio
```

Regeln gelten auch für Subdomains, die genaueste Domain gewinnt. Maximal 128 KiB und 2.000 Domains. Der Import ersetzt die Liste nur nach erfolgreicher Prüfung.

### Grenzen

- Kategorien belegen keine Seiteninhalte und keine aktive App-Nutzung.
- Domain-Traffic ist wegen gemeinsamer CDN-Adressen eine Schätzung.
- Das Zielland beschreibt die Ziel-IP, nicht den Sitz des Anbieters.
- Der Marker „BPjM-sensibel“ ist eine Heuristik, keine amtliche Indizierung.
- Nur für eigene Geräte oder mit ausdrücklicher Erlaubnis verwenden.

### Datenschutz

Die Auswertung läuft lokal auf dem Handy. Es gibt keinen eigenen Server und keine Konten. Optional sendet die Ländererkennung öffentliche Ziel-IPs an `api.country.is`; das lässt sich in „Box“ abschalten. Die Kartenansicht lädt Kacheln von OpenStreetMap. Das Box-Passwort wird nur gespeichert, wenn du es willst, und liegt dann im Android-Keystore. Details: [PRIVACY.md](PRIVACY.md).

### Version und Kontakt

Die Version trägt das Erstellungsdatum (`JJJJ.MM.TT`) plus Build-Nummer, aktuell **2026.12.29**. Neue Releases entstehen, indem `release/VERSION` geändert wird; ein Workflow baut die APK, setzt den Tag `v<Version>` und veröffentlicht sie. Entwickelt von **Sebastian Rößer**. Kontakt: [basecore@gmx.de](mailto:basecore@gmx.de). Projekt: [github.com/basecore/fritzlive](https://github.com/basecore/fritzlive).

Inoffizielle App, nicht mit AVM verbunden und nicht von AVM autorisiert. FRITZ!Box ist eine Marke der AVM GmbH.

<p align="right"><a href="#">↑ nach oben</a></p>

---

<a id="en"></a>
## 🇬🇧 English

**FritzLive** shows what happens on your home network. The app starts a capture on the FRITZ!Box, analyses DNS, mDNS, DHCP and TLS-SNI directly on the phone and needs no PC. Intended for your own devices and networks where you are allowed to capture.

### Download and install

1. Open the [latest release](https://github.com/basecore/fritzlive/releases/latest) and download `fritzlive-<version>.apk`.
2. Open the file. Android may ask you to allow installing from this source.
3. Optional: verify the file with `sha256sum -c SHA256SUMS.txt`.

Requires Android 8.0 or newer. Without a stored release key the APK is debug-signed.

### Features

| | Feature |
|---|---|
| 📡 | Capture on the FRITZ!Box itself, e.g. on `1-lan`, no PC needed |
| 📊 | Events, domains, devices, history and countries with search and filters |
| 🗂️ | Categories for streaming, gaming, social media, messengers, ads, system, cloud, shopping, smart home and VPN/DoH |
| ✍️ | Your own domain categories via TXT import, subdomains included |
| 💾 | CSV for events, domains and history, JSON for devices |
| 🔁 | Foreground service with a stop button and automatic sign-in |
| 🗺️ | Map view with OpenStreetMap, optional country lookup |
| 🔐 | Password optionally stored in the Android keystore |

### Sign-in and capture

The app signs in with the router password, optionally with a user name. The account needs permission to change settings. The capture then runs in a foreground service. Device names from the FRITZ!Box can be overridden locally, for example "Living room TV" instead of a MAC address.

### Custom categories

Under **Options → Manual domain categories → Import TXT** you pick a UTF-8 file:

```text
# One per line: domain;category
video.example.org;School
radio.example.net;Local radio
```

Rules also cover subdomains, the most specific domain wins. Up to 128 KiB and 2,000 domains. The import replaces the list only after a successful check.

### Limits

- Categories prove nothing about page content or active app usage.
- Domain traffic is an estimate because CDNs share addresses.
- The country describes the destination IP, not where the company is based.
- The "BPjM-sensitive" marker is a heuristic, not an official listing.
- Use only on your own devices or with explicit permission.

### Privacy

Everything is analysed locally on the phone. There is no own server and no account. Optionally the country lookup sends public destination IPs to `api.country.is`; you can switch it off under "Box". The map loads tiles from OpenStreetMap. The router password is stored only if you choose so, in the Android keystore. Details: [PRIVACY.md](PRIVACY.md).

### Version and contact

The version carries the creation date (`YYYY.MM.DD`) plus a build number, currently **2026.12.29**. New releases are created by changing `release/VERSION`; a workflow builds the APK, sets the tag `v<version>` and publishes it. Developed by **Sebastian Rößer**. Contact: [basecore@gmx.de](mailto:basecore@gmx.de). Project: [github.com/basecore/fritzlive](https://github.com/basecore/fritzlive).

Unofficial app, not affiliated with or authorized by AVM. FRITZ!Box is a trademark of AVM GmbH.

<p align="right"><a href="#">↑ top</a></p>

---

<a id="fr"></a>
## 🇫🇷 Français

**FritzLive** montre ce qui se passe sur votre réseau domestique. L’app lance une capture sur la FRITZ!Box, analyse DNS, mDNS, DHCP et TLS-SNI directement sur le téléphone et ne nécessite aucun PC. Prévoir un usage sur vos propres appareils et dans les réseaux où la capture est autorisée.

### Téléchargement et installation

1. Ouvrez la [dernière version](https://github.com/basecore/fritzlive/releases/latest) et téléchargez `fritzlive-<version>.apk`.
2. Ouvrez le fichier. Android peut demander d’autoriser l’installation depuis cette source.
3. Facultatif : vérifiez le fichier avec `sha256sum -c SHA256SUMS.txt`.

Android 8.0 ou plus récent requis. Sans clé de publication enregistrée, l’APK est signé en debug.

### Fonctions

| | Fonction |
|---|---|
| 📡 | Capture sur la FRITZ!Box, par ex. sur `1-lan`, sans PC |
| 📊 | Événements, domaines, appareils, historique et pays avec recherche et filtres |
| 🗂️ | Catégories : streaming, jeux, réseaux sociaux, messagerie, publicité, système, cloud, achats, maison connectée et VPN/DoH |
| ✍️ | Vos propres catégories de domaines par import TXT, sous-domaines inclus |
| 💾 | CSV pour les événements, domaines et l’historique, JSON pour les appareils |
| 🔁 | Service de premier plan avec bouton d’arrêt et reconnexion |
| 🗺️ | Carte OpenStreetMap, détection facultative des pays |
| 🔐 | Mot de passe facultatif dans le keystore Android |

### Connexion et capture

L’app se connecte avec le mot de passe de la box, éventuellement avec un nom d’utilisateur. Le compte doit pouvoir modifier les réglages. La capture tourne ensuite dans un service de premier plan. Les noms d’appareils de la FRITZ!Box peuvent être remplacés localement, par exemple « TV du salon » au lieu d’une adresse MAC.

### Catégories personnalisées

Sous **Options → Catégories de domaines manuelles → Importer TXT**, choisissez un fichier UTF-8 :

```text
# Une par ligne : domaine;catégorie
video.example.org;École
radio.example.net;Radio locale
```

Les règles couvrent aussi les sous-domaines, le domaine le plus précis gagne. Maximum 128 Kio et 2 000 domaines. L’import ne remplace la liste qu’après vérification réussie.

### Limites

- Les catégories ne prouvent rien sur le contenu des pages ni sur l’usage actif des apps.
- Le trafic par domaine est une estimation, car les CDN partagent des adresses.
- Le pays décrit l’IP de destination, pas le siège de l’entreprise.
- Le marqueur « sensible BPjM » est une heuristique, pas une inscription officielle.
- À utiliser uniquement sur vos appareils ou avec autorisation explicite.

### Confidentialité

Tout est analysé localement sur le téléphone. Il n’y a ni serveur propre ni compte. La détection des pays peut envoyer des IP publiques de destination à `api.country.is` ; elle se désactive dans « Box ». La carte charge des tuiles OpenStreetMap. Le mot de passe de la box n’est enregistré que si vous le souhaitez, dans le keystore Android. Détails : [PRIVACY.md](PRIVACY.md).

### Version et contact

La version porte la date de création (`AAAA.MM.JJ`) plus un numéro de build, actuellement **2026.12.29**. Les nouvelles versions naissent en modifiant `release/VERSION` ; un workflow construit l’APK, pose le tag `v<version>` et la publie. Développé par **Sebastian Rößer**. Contact : [basecore@gmx.de](mailto:basecore@gmx.de). Projet : [github.com/basecore/fritzlive](https://github.com/basecore/fritzlive).

Application non officielle, sans lien avec AVM et non autorisée par AVM. FRITZ!Box est une marque d’AVM GmbH.

<p align="right"><a href="#">↑ haut</a></p>
