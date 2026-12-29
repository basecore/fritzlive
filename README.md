# FritzLive

Android-App für DNS-, mDNS-, DHCP- und TLS-SNI-Auswertung eines FRITZ!Box-Mitschnitts im eigenen Heimnetz. Sie startet `capture_notimeout` direkt auf der Box und verarbeitet die Daten auf dem Handy; ein PC ist nicht erforderlich. Nur für eigene Geräte oder mit entsprechender Erlaubnis verwenden.

## Installation

Android 8 oder neuer. Unter [Actions](https://github.com/basecore/fritzlive-android/actions) den letzten erfolgreichen Lauf „Debug-APK“ öffnen und `app-debug.apk` aus dem Artefakt FritzLive-Android-Debug installieren. Der Workflow wendet vor dem Gradle-Build die Projekt-Patches an. Die App-Version steht im Dialog „Box“.

## Funktionen

- FRITZ!Box-Anmeldung per Passwort, optional mit Benutzername; Mitschnitt z. B. auf `1-lan`. Das Konto braucht das Recht für Einstellungen. Passwortspeicherung ist optional; dafür verwendet die App den Android-Keystore.
- Vordergrunddienst mit Stopp-Knopf und Neuanmeldung bei Verbindungsabbruch. Gerätenamen aus der FRITZ!Box können lokal überschrieben werden.
- Ereignisse, Domains, Geräte, Verlauf und Länderansicht; Suche, Sortierung, Kategorie- und Gerätefilter sowie Kartenansicht. Die Optionen enthalten auch das Zurücksetzen der Sitzung.
- Domainbasierte Erkennung u. a. für Streaming, Gaming, Social Media, Messenger, Werbung, System, Cloud, Shopping, Smart-Home und VPN/DoH. Der Marker „BPjM-sensibel“ ist eine Heuristik und keine amtliche Indizierung.
- CSV-Exporte für Ereignisse, Domains und DNS-Verlauf; JSON für die Geräteübersicht. Die ältere PC-Bridge unter `bridge/` wird für die Android-App nicht benötigt.

## Manuelle Domain-Kategorien importieren

Unter **Optionen → Manuelle Domain-Kategorien → TXT importieren** eine UTF-8-Textdatei auswählen. Beispielformat:

```text
# Pro Zeile: Domain;Kategorie
video.example.org;Schule
radio.example.net;Lokalradio
```

- Erlaubt sind Domainnamen ohne Schema, Pfad, Port, Platzhalter oder regulären Ausdruck. Leere Zeilen und Kommentarzeilen mit `#` werden ignoriert. Eine Regel erfasst auch Subdomains: `cdn.video.example.org` passt zur ersten Regel, `video.example.org.fremd.net` nicht. Bei mehreren passenden Regeln gewinnt die genaueste Domain.
- Maximal 128 KiB und 2.000 Domains. Der Import ersetzt die bisherige Liste nur nach erfolgreicher Prüfung. Bei einem Fehler in der Datei bleibt die alte Liste aktiv. Die Liste lässt sich im selben Menü löschen.
- Neue Ereignisse werden als `Manuell` mit deinem Kategorienamen erfasst. Eine passende eingebaute BPjM-Regel hat Vorrang. Alte Ereignisse und CSV-Einträge werden nicht umgeschrieben.

## KI-Auszug und Datenschutz

Die Schaltfläche „KI“ kopiert oder teilt einen gruppierten Auszug ohne MAC-Adressen, aber mit Gerätenamen, IP-Adressen und Domains. Der Auszug verwendet die zum Exportzeitpunkt aktive Liste und enthält nur die zu sichtbaren Domains passenden Kennzeichnungen, z. B. `[Manuell: Schule]`, nicht die vollständige importierte Datei. Der Prompt bittet darum, manuelle Kategorien getrennt zu zählen. Ausgelassene Zeilen nicht als null Treffer interpretieren. Die App lädt die importierte Datei nicht selbst hoch; prüfe den Auszug vor dem Teilen auf private Angaben.

Kategorien belegen weder Seiteninhalte noch aktive App-Nutzung. Domain-Traffic ist wegen gemeinsamer CDN-Adressen eine Schätzung. Das Zielland beschreibt die Ziel-IP, nicht den Sitz des Anbieters. Die Länderermittlung kann optional öffentliche Ziel-IPs an `api.country.is` senden; sie ist in „Box“ abschaltbar. Die Kartenansicht nutzt OpenStreetMap.

## Kontakt

[GitHub: basecore](https://github.com/basecore)
