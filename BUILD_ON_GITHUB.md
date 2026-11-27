# Build the JAR using GitHub Actions (no Gradle installation needed on your phone)

1. Extract this ZIP on a computer, or upload the ZIP contents to a new GitHub repository. The files `build.gradle`, `settings.gradle`, `gradle.properties`, `src/`, and `.github/` must be at the repository root (not nested inside another folder).
2. On GitHub, open the repository's **Actions** tab and enable Actions if prompted.
3. Select **Build RequiemFPS** on the left, then press **Run workflow** → **Run workflow**.
4. Wait for the run to finish. A green check means the build succeeded; a red X means it failed.
5. Open the completed run, scroll to **Artifacts**, and download `RequiemFPS-Advanced-1.16.5`.
6. Extract the downloaded artifact ZIP. The `.jar` inside `build/libs` is the mod. Put only that `.jar` into a copied/test FoldCraft profile's `mods` folder.

Requirements: the repository must be accessible to GitHub Actions. This workflow downloads Gradle and Fabric/Minecraft dependencies from their normal repositories, so it needs network access. A successful compile still does not prove the mod is compatible with every mod in your pack; test a copied profile first.
