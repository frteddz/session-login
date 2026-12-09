# Session Login

A client side Fabric mod for Minecraft 1.21.11. It saves access tokens in a local JSON file and lets me switch accounts from the main menu, the multiplayer screen, and the singleplayer screen.

I made this with an AI assistant. It wrote most of the code, I told it what to build and checked the result. Figuring out that Minecraft renamed `Session` to `User` was the fun part.

## How it works

Add an account by pasting a Minecraft access token into the accounts screen. The mod asks the official Mojang profile endpoint for the name and UUID, reads the expiry from the JWT itself, then saves the account under `.minecraft/config/sessionlogin/accounts.json`.

Clicking an account swaps the active session and returns to the screen I came from. Expired or rejected tokens are greyed out and clicking them shows a message instead of doing anything dramatic. The Recheck button asks the same Mojang endpoint whether each saved token still works.

Tokens are stored as plain text in that config file, so treat the file like a password. The mod never sends a token anywhere except `https://api.minecraftservices.com`. There is no telemetry, analytics, or webhook code. Apart from the lookup and recheck, everything works offline.

This does not refresh tokens. When Minecraft expires a token, I need to get a new one and add it again.

## Building

Use Java 25 to run Gradle, which compiles the mod for Java 21.

```
./gradlew build
```

The jar lands in `build/libs`. Drop it into the mods folder next to Fabric API.

## License

CC0 1.0. Do whatever you want with the code, no strings attached.
