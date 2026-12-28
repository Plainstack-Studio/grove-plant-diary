package com.grove.plantcare.data.update

/**
 * Central GitHub Releases target for the in-app update checker.
 * Change [GITHUB_REPOSITORY] when the public repository owner or name changes.
 */
object UpdateCheckerConfig {
    const val GITHUB_REPOSITORY = "Plainstack-Studio/grove-plant-diary"

    const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/$GITHUB_REPOSITORY/releases/latest"
}
