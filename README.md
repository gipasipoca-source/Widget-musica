# Widget Musica

Widget musicale in stile One UI 9 per Android. Mostra copertina, titolo, artista, barra di avanzamento con tempo attuale e durata totale. Lo sfondo è la copertina sfocata, con sfocatura e opacità regolabili.

Funziona con **Metrolist** (e in generale con qualsiasi app che pubblica una MediaSession standard).

## Come funziona

- `MediaListenerService` (NotificationListenerService) legge le sessioni multimediali attive del sistema.
- Il widget mostra la sessione in riproduzione; la posizione è aggiornata ogni secondo mentre la musica suona.
- Nella schermata di configurazione (anche aprendo l'app o toccando il widget) si regolano:
  - **Opacità dello sfondo**: più è bassa, più si vede la sfocatura della copertina;
  - **Intensità sfocatura**.

## Installazione

1. Apri il progetto in Android Studio (oppure compila con `./gradlew assembleDebug`).
2. Installa l'APK su Android 8.0 o superiore.
3. Apri **Widget Musica** e tocca **Concedi accesso alle notifiche**, quindi attiva Widget Musica.
4. Aggiungi il widget dalla schermata Home.

## Note

- L'accesso alle notifiche è richiesto solo per leggere le sessioni multimediali; l'app non legge né mostra le notifiche.
- Non è richiesto alcun account: i dati arrivano da Metrolist tramite la sessione di sistema.
