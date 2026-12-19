# early-login

Minecraft 1.21.1 NeoForge client mod (zero external dependencies) that detects server login prompts on the Netty IO thread and immediately sends a real `ServerboundChatCommandPacket`, completing login even when the Render thread is frozen during first world join.

在 Netty 网络收包层提前识别服务器的登录提示，并直接回发真实的 `/login` 指令包（`ServerboundChatCommandPacket`），解决首次进服画面卡顿导致登录超时被踢的问题。

## Features

- **Netty-layer early detection**: Responds before `PacketUtils.ensureRunningOnSameThread` queues packets onto the Render thread.
- **Real command packet**: Always sends `ServerboundChatCommandPacket` (leading `/` stripped). Never uses `sendChat` or inspects `ClientboundPlayerChatPacket`.
- **In-game hot-reload UI**: Open `Mods → Early Login → Config` from the Title Screen or Pause Menu. Saving atomically writes `<gameDir>/config/earlylogin.json` and swaps a `volatile` compiled snapshot with zero restart.
- **Flexible rules & safety guards**:
  - Per-server profiles (`host:port` / `host`, optional username, custom command template `$p` / `{password}`, optional custom rule overrides)
  - Built-in English & Chinese positive rules + exclude rules (blocks success/error/self-trigger messages)
  - Built-in live Rule Tester with masked preview (`/login ******`)
  - Default `maxSendsPerConnection = 1`, `cooldownMs = 3000`, `listenWindowSeconds = 180` (`0` = unlimited), `rearmOnServerSwitch = false`
  - Lightweight client command `/earlylogin reload` (no password arguments)

## Security & Boundaries

- Not an auto-register mod, password manager, or cloud sync tool.
- Never logs plaintext passwords or resolved commands.
- Local passwords are stored with basic obfuscation (`obf1:` + XOR with `<gameDir>/config/earlylogin.key` + Base64). **This only prevents casual plaintext reading and is not strong encryption against a local attacker or malware.**

## Build

Requires **Java 21**.

```bash
./gradlew test build
```

Output jar: `build/libs/earlylogin-0.1.0.jar`

*(If behind a local proxy, pass `-Dhttp.proxyHost=... -Dhttp.proxyPort=... -Dhttps.proxyHost=... -Dhttps.proxyPort=...` via `GRADLE_OPTS`.)*

## License

[MIT](LICENSE)
