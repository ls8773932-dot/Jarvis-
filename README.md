# JARVIS AI — Android MVP

An Android-first personal assistant prototype built with Kotlin and Jetpack Compose.

## Current MVP
- JARVIS-style dark interface
- Hindi speech input using Android speech recognition
- Hindi text-to-speech replies
- OpenAI-compatible chat endpoint configuration
- API key stored with Android EncryptedSharedPreferences
- GitHub Actions workflow to build a debug APK

## Build APK
1. Open the **Actions** tab.
2. Select **Build JARVIS AI APK**.
3. Tap **Run workflow** (or push a commit to `main`).
4. Download the `JARVIS-AI-debug` artifact from the completed run.

## AI provider setup
Open the app, tap the gear icon, and enter:
- API endpoint (default: OpenRouter-compatible chat completions URL)
- Model ID supported by your provider
- Your own API key

Free provider models and quotas change. This project does not include a paid API or promise unlimited AI usage. Never commit API keys to GitHub.

## Android requirements
- Minimum Android: 8.0 (API 26)
- Target SDK: 35

## Roadmap
1. MVP chat + voice
2. Web search and tool-calling agent
3. Permission-based Android actions
4. Local memory and automation

This is an early prototype, not a full Muse-like autonomous agent yet.
