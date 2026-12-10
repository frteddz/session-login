# Session Login

[![Release](https://img.shields.io/github/v/release/frteddz/session-login)](https://github.com/frteddz/session-login/releases)
[![Downloads](https://img.shields.io/github/downloads/frteddz/session-login/total)](https://github.com/frteddz/session-login/releases)
![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11-green)
![Java](https://img.shields.io/badge/Java-21-orange)
![Mod loader](https://img.shields.io/badge/Mod%20loader-Fabric-orange)
![License](https://img.shields.io/badge/license-CC0--1.0-blue)

A client side Fabric mod for Minecraft 1.21.11. It saves access tokens locally and lets you switch accounts from the main menu, the multiplayer screen, and the singleplayer screen.


## Features

- Save an account by pasting a Minecraft access token or a Microsoft token.
- Optionally save a Microsoft refresh token and use the Refresh or Refresh All buttons to get new access tokens.
- Browse and search accounts in a compact list with a detail panel showing expiry, countdown, masked tokens, and local use stats.
- Expired or rejected tokens are greyed out and cannot be used to log in.
- Open the accounts screen from the main menu, multiplayer, and singleplayer screens.

## How it works

A Minecraft token is stored directly. A Microsoft access token or a Microsoft refresh token is exchanged through the official Microsoft, Xbox Live, and Minecraft services endpoints into a Minecraft access token. The mod then asks the official Mojang profile endpoint for the name and UUID, reads the expiry from the JWT, and saves the result in `.minecraft/config/sessionlogin/accounts.json`. Legacy `M.C...` refresh tokens are refreshed with the legacy Minecraft client ID and are saved with any rotated refresh token Microsoft returns. The accounts screen layout is inspired by In-Game Account Switcher, which is LGPL-3.0, but no code was copied from it.

Clicking an account swaps the current session to that account and returns to the screen you came from. Recheck asks Mojang whether each saved token still works. Refresh and Refresh All exchange a stored Microsoft refresh token for a fresh access token, so you can get a new token without pasting one again.

## Security

Tokens are stored as plain text in the config file, so treat that file like a password. The mod only sends tokens to `https://login.live.com`, `https://user.auth.xboxlive.com`, `https://xsts.auth.xboxlive.com`, and `https://api.minecraftservices.com`. There is no telemetry, analytics, or webhook code. Everything except adding, rechecking, and refreshing works offline. Full tokens are never printed or logged, and the interface only shows the last few characters.

Refresh depends on having a valid refresh token from your own Microsoft login. A bad or expired token is rejected by Microsoft, and the mod shows a message instead of changing the session.

## Install

Install Fabric Loader and Fabric API for Minecraft 1.21.11, then place the mod jar in the `mods` folder. Java 21 or newer is required at runtime.

## Building

Use Java 25 to run Gradle. The mod itself compiles for Java 21.

```
./gradlew build
```

The jar is written to `build/libs`.

## Disclaimer

YES this project is **assisted** with AI stop asking.

## License

CC0 1.0. No restrictions.

Not affiliated with or approved by Mojang or Microsoft.
