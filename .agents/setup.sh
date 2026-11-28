#!/usr/bin/env bash
set -euo pipefail

# Strip non-interactive early-return guard from ~/.bashrc if present so
# non-interactive shells pick up any persisted PATH/env exports.
sed -i '/case \$- in/,/esac/d' "$HOME/.bashrc" 2>/dev/null || true

# Configure Gradle init script to use Google's official Maven Central mirror,
# avoiding HTTP 429 rate-limits on shared cloud egress IPs.
mkdir -p "$HOME/.gradle/init.d"
cat > "$HOME/.gradle/init.d/maven-mirror.gradle" <<'EOF'
def gcsMirror = "https://maven-central.storage-download.googleapis.com/maven2/"

def rewriteRepos = { repos ->
    repos.all { repo ->
        if (repo instanceof org.gradle.api.artifacts.repositories.MavenArtifactRepository) {
            def url = repo.url?.toString() ?: ""
            if (url.startsWith("https://repo.maven.apache.org/maven2") || url.startsWith("https://repo1.maven.org/maven2")) {
                repo.setUrl(gcsMirror)
            }
        }
    }
}

beforeSettings { settings ->
    // Search Google's Maven Central mirror before gradlePluginPortal() so
    // portal 303 redirects to repo.maven.apache.org do not fail with HTTP 429.
    settings.pluginManagement.repositories.maven {
        name = "MavenCentralGcsMirror"
        url = uri(gcsMirror)
    }
    rewriteRepos(settings.buildscript.repositories)
    rewriteRepos(settings.pluginManagement.repositories)
    rewriteRepos(settings.dependencyResolutionManagement.repositories)
}

allprojects {
    rewriteRepos(buildscript.repositories)
    rewriteRepos(repositories)
}
EOF

# Ensure Gradle wrapper is executable and warm up wrapper + plugin resolution.
chmod +x ./gradlew
./gradlew :app:help --no-daemon

# Install web module dependencies if pnpm is available.
if command -v pnpm >/dev/null 2>&1 && [ -d modules/web ]; then
    pnpm --dir modules/web install --frozen-lockfile --config.strict-dep-builds=false
fi
