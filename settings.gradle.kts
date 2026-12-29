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

// 作業ツリー内のディレクトリ削除に制限がある macOS のローカル環境向けに一時出力を提供する。
if (
    providers.gradleProperty("useTemporaryBuildDir").orNull == "true" &&
        System.getProperty("os.name") == "Mac OS X" &&
        !providers.environmentVariable("CI").isPresent
) {
    // プラグインが出力先を参照する前に、worktree ごとに独立した一時領域へ切り替える（#1179）。
    gradle.lifecycle.beforeProject {
        val checkout = UUID.nameUUIDFromBytes(rootDir.absolutePath.toByteArray())
        val output = File(System.getProperty("java.io.tmpdir"), "toy-box/$checkout")
        layout.buildDirectory.set(output.resolve(projectDir.relativeTo(rootDir)).resolve("build"))
    }
}
