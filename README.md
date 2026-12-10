# MA Remote

An Android Auto app for controlling [Music Assistant](https://music-assistant.io) speakers through Home Assistant.

- **Speakers:** every Music Assistant player with album art, what it's playing and volume; linked groups are marked.
- **Speaker controls:** play/pause, previous, next, volume ±5%, Play everywhere / Unlink.
- **Favourites:** Music Assistant favourite playlists, radio, albums, artists and songs; pick which speaker they play on.

## Screenshots

> These are **mockups** of the car screens, drawn to match what the app shows. Real screenshots will replace them once the head unit is running.

![Speakers list with album art, what's playing and volume](docs/ma-speakers.png)

| Speaker controls | Favourites |
|---|---|
| ![Speaker controls](docs/ma-player.png) | ![Favourites](docs/ma-favourites.png) |

## Setup
1. Build with `gradlew assembleDebug` (JDK 17+) and install the APK on your phone.
2. Open MA Remote on the phone and enter your Home Assistant address and a long-lived access token (Profile → Security). Add your external https address as the fallback if you use a wireless Android Auto adapter. The Music Assistant config entry ID is needed for favourites (Settings → Devices & services → Music Assistant, in the URL).
3. Tap **Save and test** — it lists the speakers it finds.
4. Android Auto → Settings → tap Version 10 times → ⋮ Developer settings → turn on **Unknown sources**.

The token is stored only on the phone.

## License

MIT, see [LICENSE](LICENSE).
