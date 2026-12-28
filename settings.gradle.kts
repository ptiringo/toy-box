import java.util.UUID

pluginManagement {
    repositories {
        gradlePluginPortal()
        // detekt 2.x (alpha) は dev.detekt namespace で Maven Central のみに公開されているため追加する
        mavenCentral()
    }
}

rootProject.name = "api"

// detekt のカスタムルール（プロジェクト固有のアーキテクチャ規約強制）を提供するモジュール。
// 本体 build の detektPlugins に組み込んで使う。
include(":detekt-rules")

// macOS の Codex ではシークレット保護により、空でも作業ツリー内のディレクトリを削除できない。
// Stop フックには CODEX_SANDBOX が渡らないため、.codex/hooks.json が指定する状態保存先で識別する。
val codexOnMac =
    System.getProperty("os.name") == "Mac OS X" &&
        (providers.environmentVariable("CODEX_SANDBOX").orNull == "seatbelt" ||
            providers.environmentVariable("TOY_BOX_STOP_STATE_DIR").isPresent)

if (codexOnMac && !providers.environmentVariable("CI").isPresent) {
    // プラグインが出力先を参照する前に、worktree ごとに独立した一時領域へ切り替える（#1179）。
    gradle.lifecycle.beforeProject {
        val checkout = UUID.nameUUIDFromBytes(rootDir.absolutePath.toByteArray())
        val output = File(System.getProperty("java.io.tmpdir"), "toy-box/$checkout")
        layout.buildDirectory.set(output.resolve(projectDir.relativeTo(rootDir)).resolve("build"))
    }
}
