plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.kotlin.power.assert)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.springdoc.openapi.gradle)
    alias(libs.plugins.ktfmt)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
}

group = "com.example"

version = "0.0.1-SNAPSHOT"

java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }

repositories { mavenCentral() }

dependencies {
    @Suppress("VulnerableLibrariesLocal", "RedundantSuppression")
    implementation(platform(libs.springdoc.openapi.bom))
    implementation(platform(libs.jmolecules.bom))
    implementation(platform(libs.spring.ai.bom))

    implementation("org.springframework.boot:spring-boot-starter-web")
    // MCP インターフェース（REST と並ぶ adapter）。Spring AI 2.0 の MCP server を WebMVC(SSE/Streamable)
    // トランスポートで配線する。@McpTool 注釈付き Bean を annotation scanner が自動登録する。採否は ADR-0035。
    implementation(libs.spring.ai.starter.mcp.server.webmvc)
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // 認証は GCP Identity Platform に委譲し、本 API は OAuth2 リソースサーバとして ID トークン（JWT）を
    // 検証するだけとする（ADR-0064）。issuer-uri から OIDC discovery で JWKS まで解決するため、
    // JwtDecoder は自前で組まない。ロール・権限は JWT の claim に載せず自前 DB を出所とする。
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    // 永続化アクセス（Spring Data JDBC + Flyway）。集約 write は Spring Data JDBC（集約 = 永続化境界）。
    // 本番ランタイムの datasource は Prisma Postgres（実 PostgreSQL v17）へ配線する（#451 / ADR-0044）。
    // ローカル/CI/smoke/テストは全て PostgreSQL（組み込み H2 は cutover で全面脱却済み）。永続化の契約
    // テストは本番ターゲットの PostgreSQL を Testcontainers で用意して検証する（ADR-0027 / #422）。
    implementation(libs.spring.boot.starter.data.jdbc)
    // Flyway は starter で引く。Spring Boot 4 は autoconfig を機能別モジュールに分割しており、
    // FlywayAutoConfiguration は spring-boot-autoconfigure ではなく専用モジュール spring-boot-flyway
    // に移った。素の flyway-core だけだと autoconfig が classpath に無く、エラーも出さず migrate が
    // 走らない（#421）。starter-flyway が spring-boot-flyway(autoconfig) + spring-boot-jdbc +
    // flyway-core を引き込む。
    implementation(libs.spring.boot.starter.flyway)
    // ローカル開発（bootRun）時に compose.yaml の PostgreSQL を自動起動し datasource を自動配線する。
    // developmentOnly のため本番イメージ（bootBuildImage）・テスト classpath には載らない（#451）。
    developmentOnly(libs.spring.boot.docker.compose)
    // PostgreSQL ドライバと Flyway の PostgreSQL モジュール（Flyway 10+ は DB 別サポートをモジュール分割）。
    // 本番ランタイムは Prisma Postgres（実 PostgreSQL v17）へ接続するため runtimeOnly で本番 jar に載せる
    // （#451 / ADR-0044）。契約テスト（Testcontainers）でも runtimeOnly は testRuntimeClasspath に含まれる。
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.flyway.database.postgresql)
    // Jackson 3（tools.jackson）用の Kotlin モジュール。springdoc 3.2.1 以降は swagger-core 3.0 が
    // Jackson 3 の mapper でモデルを読むため、これが無いと Kotlin の non-null から OpenAPI の
    // required を導けず、ほぼ全スキーマの required が消える（#1068 で実測: 39 → 3）。
    // Boot 4 の Spring MVC も Jackson 3 を使うため、実行時の (de)serialize にも効く。
    // Jackson 2 用（com.fasterxml.jackson.module）は swagger-core の Jackson 3 移行で
    // 使い手が無くなったため外した。
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation(libs.java.uuid.generator)
    implementation(libs.kotlin.result)
    implementation(libs.jmolecules.ddd)
    implementation(libs.jmolecules.events)
    implementation(libs.jmolecules.cqrs.architecture)
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation(libs.springdoc.openapi.starter.webmvc.ui)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-resttestclient")
    // @WebMvcTest スライスに SecurityAutoConfiguration（＝HttpSecurity の供給元）を登録する。Boot 4 では
    // spring-boot-security-oauth2-resource-server が自分の autoconfig だけをスライスへ持ち込むため、
    // これが無いと OAuth2ResourceServerWebSecurityAutoConfiguration が HttpSecurity を解決できず
    // 全 slice のコンテキストが起動しない。spring-security-test（MockMvc の認証ヘルパ）も推移で入る。
    testImplementation("org.springframework.boot:spring-boot-security-test")
    testImplementation(libs.mockk)
    testImplementation(libs.springmockk)
    testImplementation(libs.archunit.junit5)
    testImplementation(libs.jmolecules.archunit)
    // 永続化の契約テストは Testcontainers(PostgreSQL) で本番ターゲット DB に対して検証する（ADR-0027 / #422）。
    // コンテナはシングルトン起動し接続先を @DynamicPropertySource（spring-test）で注入するため、
    // @ServiceConnection 用の spring-boot-testcontainers や JUnit5 拡張モジュールは要らず postgresql モジュール
    // 1 本でよい（core は推移取得）。アーティファクト ID は Testcontainers 2.0 の testcontainers-<module> 体系。
    testImplementation(libs.testcontainers.postgresql)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // プロジェクト固有の detekt カスタムルール（domain/application で throw しない 等）を detekt 実行時に組み込む
    detektPlugins(project(":detekt-rules"))
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
        // コンパイラ警告をエラー扱いにして混入をビルドで止める（警告ゼロ運用）。
        // detekt / ArchUnit / kover と同列の機械強制ゲート。個別に許容する場合は
        // @Suppress か -Xwarning-level=<ID>:warning で逃がす。
        allWarningsAsErrors = true
    }
}

// テストを起動する前に Docker の到達性を確かめるプローブ（#847 / ADR-0071）。
// 設定フェーズで値を確定させ、タスクアクションからは project を触らない（configuration cache は
// problems=fail で運用しているため、doFirst の中で project を参照すると設定フェーズごと落ちる）。
val dockerProbeScript =
    layout.projectDirectory.file("scripts/check-docker-available.sh").asFile.absolutePath
// CI には Docker が必ずあるので、プローブは純粋な追加コストにしかならない。ローカル専用にする。
val runningOnCi = providers.environmentVariable("CI").isPresent

tasks.withType<Test> {
    useJUnitPlatform()
    // Docker 不在ならテストを 1 件も走らせずに落とす（#847）。
    //
    // Testcontainers に到達性が無いと、共有コンテナを起動する PostgresContainerSupport の静的
    // 初期化が ExceptionInInitializerError で落ち、以降その基底クラスに触る全テストが
    // NoClassDefFoundError を投げ続ける。実測（#690 の作業中）では 172 件の失敗のうち真因は 1 件で、
    // 失敗一覧の先頭に出るとも限らないため「並列化でテストが壊れた」と誤診しかけた。原因 1 つに
    // 対して失敗 1 つを返すのがこのガードの役割で、ゲートの範囲は変えない。
    //
    // pre-push では lefthook の docker-available（ADR-0071）と二重に走るが、これは許容する。
    // 環境変数で片方を抑止する仕組みは置かない —— 誤って抑止されたときに「ガードが効いていないのに
    // 気づけない」危険側へ転ぶため（.claude/rules/gates.md の「忘れても安全側」）。lefthook 側を
    // 残すのは、Gradle の起動と設定フェーズ（worktree では --no-daemon）を待たずに数秒で落ちること
    // 自体が ADR-0071 の価値だから。重複するのは数秒で、全テストを回す pre-push の中では無視できる。
    if (!runningOnCi) {
        // スクリプトのパスをローカルへ束縛してから doFirst に渡す。ラムダの中でトップレベルの
        // `dockerProbeScript` を直に読むと、Kotlin DSL ではビルドスクリプトオブジェクトごと
        // キャプチャされ、configuration cache が「cannot serialize Gradle script object
        // references」で落ちる（実測）。
        val probeScript = dockerProbeScript
        doFirst {
            val probe =
                ProcessBuilder(probeScript)
                    // 出力は inheritIO せずパイプで受ける。タスクアクションは Gradle デーモンの
                    // プロセス内で走るため、inheritIO ではデーモンの stdout へ流れて呼び出した
                    // 端末には何も出ない（実測。「詳細は上のメッセージ」と言いながら本文が消える）。
                    .redirectErrorStream(true)
                    // 対処の案内を Gradle 経路向けに切り替える（pre-push 向けの LEFTHOOK_EXCLUDE の
                    // 案内はここでは的外れになる）。
                    .apply { environment()["DOCKER_PROBE_CALLER"] = "gradle" }
                    .start()
            // waitFor より先に読み切る（パイプバッファが埋まるとプローブ側が書き込みで止まる）。
            val output = probe.inputStream.bufferedReader().use { it.readText() }
            if (probe.waitFor() != 0) {
                throw GradleException("テストを起動しませんでした。\n\n$output")
            }
        }
    }
    // テスト JVM の CDS（Class Data Sharing）を明示的に切る。
    // Kover の JVM agent は MANIFEST の `Boot-Class-Path` で自分自身をブートストラップクラスパスへ
    // 追記するため、JDK 既定の CDS アーカイブ（lib/server/classes.jsa）が存在する環境では
    // 「Sharing is only supported for boot loader classes because bootstrap classpath has been
    // appended」という VM 警告がテスト起動のたびに出る（CI の Linux ランナーで再現。macOS の
    // Temurin は classes.jsa を同梱しないため CDS 自体が無効でローカルには現れない）。
    // テストで CDS の起動短縮は活用していないので、切って警告ごと消す（#383）。
    jvmArgs("-Xshare:off")
    // maxParallelForks（テスト JVM の並列フォーク）は意図的に既定（1）のまま据え置く。
    // 計測上、単一モジュール・小規模スイートの本プロジェクトでは forks を増やすと逆に遅くなる
    // （42s→97s @ forks=4）。コンテキストキャッシュ統計の実測では distinct な ApplicationContext は
    // 16 個・ヒット率 99.7%（hit 4860 / miss 16）で、:test の時間は「一度きりの 16 コンテキスト構築 +
    // JVM ウォームアップ」が支配的。Spring のキャッシュは JVM 単位のためフォークすると 16 構築が
    // 各 JVM で重複し JVM 起動も N 倍になる。
    // 詳細・根拠は ADR-0015 / #349、コンテキストを 18 → 16 に畳んだ経緯は ADR-0077 / #817。
    //
    // 一方 **JVM 内のクラス間並列は採用する**（#690 / ADR-0079）。CI 実測（各 8 回）で :test が
    // 74.0s → 65.5s（-11.5%, 並べ替え検定 p=0.030）、ローカル（8 論理コア・8 ペア）でも 7/8 のペアで
    // 速く 79.0s → 68.5s（-13.3%, 符号検定 p=0.035）。コンテキストキャッシュは並列でも劣化しない
    // （baseline / parallel とも size=16 / hit=4860 / miss=16 / failure=0 で完全一致）。
    //   - mode.default=same_thread        … クラス内のメソッドは逐次のまま（既存テストの前提を崩さない）
    //   - mode.classes.default=concurrent … クラス間だけ並列にする
    // 並列にしないテストは @Execution(SAME_THREAD) で個別に閉じる。対象は 2 つ:
    //   - DB を触るテスト … 全テーブル TRUNCATE（ADR-0070）が並行実行と両立しないため。
    //     PostgresContainerSupport のクラス注釈が @Inherited で継承先すべてに効く。
    //   - @WebMvcTest スライス … @MockkBean（springmockk＝@MockBean 機構）が Spring 公式
    //     「Parallel Test Execution」の非推奨条件に該当するため。付け忘れは
    //     ControllerContractRulesTest.webMvcTestsRunInSameThread が機械強制する。
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "same_thread")
    systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
    // ユビキタス言語カタログの再生成フラグ（-DubiquitousLanguage.update=true）をフォークした JVM へ引き渡す。
    // UbiquitousLanguageCatalogTest が docs/ubiquitous-language.md の自動生成ブロックを書き戻すために参照する。
    System.getProperty("ubiquitousLanguage.update")?.let {
        systemProperty("ubiquitousLanguage.update", it)
    }
}

// bootBuildImage（Paketo buildpacks）が本番コンテナへ載せる JRE のメジャーバージョンを明示する。
// 未指定だと Liberica buildpack の既定 LTS（現状 21）が選ばれ、toolchain 25 でコンパイルした bytecode
// （major 69）を JRE 21 が読めず UnsupportedClassVersionError で起動失敗する。toolchain と揃えて 25 に
// 固定し、container-smoke-test.yml が本番相当のメモリ制約で起動を検証する。
//
// builder と platform も明示する。既定の builder は `:latest` で、2026-10-23 に上流がこれを arm64 だけの
// 単一 manifest に差し替えた。platform 未指定だと Spring Boot は builder の architecture から run image
// の platform を決めるため、x64 ランナーで arm64 の run image を引き `exec format error` で落ちた。
// - builder はバージョンタグに固定し、`gradle/paketo-builder/Dockerfile` の FROM 行から読む。Dependabot が
//   週次で上げる PR を出し、Container Smoke Test が amd64 でのビルドと起動を確かめる（ADR-0088）。
// - platform は Cloud Run に合わせて linux/amd64。arm64 マシンのローカル実行はエミュレーションになる。
//   ネイティブで試したいだけなら `./gradlew bootBuildImage --imagePlatform=linux/arm64` で上書きできる。
tasks.named<org.springframework.boot.gradle.tasks.bundling.BootBuildImage>("bootBuildImage") {
    // configuration cache に載せるため、map のラムダからスクリプトのプロパティを参照しない。
    val dockerfile = "gradle/paketo-builder/Dockerfile"
    builder =
        providers.fileContents(layout.projectDirectory.file(dockerfile)).asText.map { text ->
            Regex("""^FROM\s+(\S+)""", RegexOption.MULTILINE).find(text)?.groupValues?.get(1)
                ?: error("FROM 行が見つからない: $dockerfile")
        }
    imagePlatform = "linux/amd64"
    environment.put("BP_JVM_VERSION", "25")
}

ktfmt {
    // Kotlin 公式コーディング規約準拠（4 space indent / 100 char limit）
    kotlinLangStyle()
}

detekt {
    // 雛形を上書きする形で `config/detekt/detekt.yml` を適用する
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    // フォーマット系の自動修正は ktfmt が担当するため detekt 側では無効化する
    autoCorrect = false
    parallel = true
}

// detekt は自身をビルドした Kotlin と実行時の Kotlin の一致を要求する（不一致だと「detekt was compiled
// with Kotlin X but is currently running with Y」で落ちる）。ところが Spring の dependency-management は
// 全 configuration の Kotlin をプロジェクトの Kotlin 版へ揃えるため、detekt 用 classpath の
// `kotlin-compiler {strictly X}` まで上書きしてしまう。detekt の configuration に限り、Kotlin 系依存を
// detekt 自身が要求した版へ戻す（版をハードコードしないので detekt を上げれば自動で追従する）。
// これにより Kotlin と detekt を別々に更新できる。
configurations
    .matching { it.name == "detekt" }
    .configureEach {
        resolutionStrategy.eachDependency {
            val requestedVersion = requested.version
            if (requested.group == "org.jetbrains.kotlin" && requestedVersion != null) {
                useVersion(requestedVersion)
                because("detekt は自身をビルドした Kotlin でしか動かないため")
            }
        }
    }

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    jvmTarget = "25"
    reports {
        html.required.set(true)
        // checkstyle が detekt 2.x の XML 互換レポート
        checkstyle.required.set(true)
        sarif.required.set(true)
        markdown.required.set(true)
    }
}

kover {
    // 検証ゲート専用に total と同一内容の variant を複製する。
    // Kover 0.9 の検証ルールはパッケージ単位のフィルタを持てないため、
    // 「全体を見せるレポート（total）」と「成熟パッケージだけを検証する variant（mature）」を分ける。
    currentProject {
        copyVariant("mature", "jvm")
        // E2E（Karate）は check/pre-push に載せない設計のため、Kover 計測からも外す。
        // これにより koverGenerateArtifactJvm が e2eTest に依存せず、check から e2eTest が除外される。
        instrumentation {
            disabledForTestTasks.add("e2eTest")
            disabledForTestTasks.add("replay")
        }
    }

    reports {
        // 全レポート共通の除外。カバレッジ対象として意味を持たないものだけを外す。
        filters {
            excludes {
                // エントリーポイント（main / Spring ブートストラップ）はカバレッジ対象外
                classes("com.example.api.ApiApplication*")
            }
        }

        // total: コードの全体像を見せるレポート（穴の可視化が目的なので絞り込まない）。
        total {
            xml {
                // CI で集計するため XML を常に生成する
                onCheck = false
            }
            html {
                title = "toy-box カバレッジ"
                onCheck = false
            }
            // koverLog: CI の Job Summary に流すための 1 行集計（外部 Action 不要）
            log {
                groupBy = kotlinx.kover.gradle.plugin.dsl.GroupingEntityType.APPLICATION
                coverageUnits = kotlinx.kover.gradle.plugin.dsl.CoverageUnit.LINE
                aggregationForGroup =
                    kotlinx.kover.gradle.plugin.dsl.AggregationType.COVERED_PERCENTAGE
                format = "全体（探索領域含む）の行カバレッジ: <value>%"
            }
            // total はルールを持たない可視化専用レポート。検証ゲートは mature variant が担うため、
            // total の verify を check から外す。これを残すと check 実行時に koverVerify(total) と
            // koverVerifyMature が並列で走り、copyVariant で複製した両 variant が中間成果物を共有する
            // 結果、total が先に走ると mature の検証がフィルタ前（全体）の値を掴んで誤検知する
            // （Linux 等でタスク順が入れ替わると顕在化するレース）。
            verify { onCheck = false }
        }

        // mature: 検証ゲートを「成熟領域のみ」に絞る。
        // includes 列挙ではなく excludes 反転: 全体をゲートし、探索段階のパッケージだけ明示除外する。
        // 新パッケージは既定でゲート対象に入り、除外し忘れても「より厳しくなる」安全側に倒れる。
        variant("mature") {
            filtersAppend {
                excludes {
                    packages(
                        // 探索段階（レイヤーごとのテスト未整備）。成熟したらこの行を外す＝ゲート対象へ昇格。
                        "com.example.api.domain.racing.model.race",
                        "com.example.api.domain.racing.service",
                        // e2eTest ソースセットのクラス（E2E テスト本体）を除外。
                        // アプリケーションロジックではなくテスト基盤コードのため。
                        "com.example.api.e2e",
                        // dbdoc ソースセットの tbls ドキュメント生成ロジックを除外。
                        // アプリケーションロジックではなくツール基盤コードのため。
                        "com.example.api.dbdoc",
                        // replay ソースセット（帰納的検証ハーネス）を除外。アプリロジックではなく検証基盤。
                        "com.example.api.replay",
                    )
                }
            }
            // diff-cover に食わせる excludes 適用済み XML。onCheck=false で check には載せない
            // （生成は CI/ローカルで明示タスク実行する）。
            xml { onCheck = false }
            log {
                groupBy = kotlinx.kover.gradle.plugin.dsl.GroupingEntityType.APPLICATION
                coverageUnits = kotlinx.kover.gradle.plugin.dsl.CoverageUnit.LINE
                aggregationForGroup =
                    kotlinx.kover.gradle.plugin.dsl.AggregationType.COVERED_PERCENTAGE
                format = "成熟ゲート対象の行カバレッジ（分岐も別途ゲート）: <value>%"
            }
            verify {
                onCheck = true
                rule("成熟領域の行・分岐カバレッジ（リグレッション防止のラチェット）") {
                    bound {
                        // 実測 97.35%（3417/3510 行）を 95 に固定したラチェット（#735）。
                        // 余裕 2.35pt ≒ 82 行。手動ラチェットのため、実測が上がったら手で上げる。
                        minValue = 95
                        coverageUnits = kotlinx.kover.gradle.plugin.dsl.CoverageUnit.LINE
                        aggregationForGroup =
                            kotlinx.kover.gradle.plugin.dsl.AggregationType.COVERED_PERCENTAGE
                    }
                    bound {
                        // 実測 90.36%（675/747 分岐）を 85 に固定したラチェット（#735）。
                        // BRANCH は母集団が LINE の約 1/4.7 と小さく 1 分岐の重みが効くため、
                        // LINE（2.35pt）より厚い 5.36pt ≒ 40 分岐ぶんの余裕を残す。
                        minValue = 85
                        coverageUnits = kotlinx.kover.gradle.plugin.dsl.CoverageUnit.BRANCH
                        aggregationForGroup =
                            kotlinx.kover.gradle.plugin.dsl.AggregationType.COVERED_PERCENTAGE
                    }
                }
            }
        }
    }
}

// --- E2E（ブラックボックス API テスト） ---
// 専用ソースセットに隔離する。ArchUnit は src/test のみ走査し、Kover は test タスクに紐づくため、
// E2E は規約検査・カバレッジゲートのいずれの対象にもならない（探索的な E2E がゲートを揺らさない）。
// アプリを実 port で起動し（@SpringBootTest RANDOM_PORT + RestTestClient）、HTTP 越しに叩く（ADR-0056）。
sourceSets {
    create("e2eTest") {
        // main の出力を載せることで @SpringBootApplication などのアプリ設定クラスをスキャンできる。
        // PostgresContainerSupport（src/test）を再利用するため test の出力もクラスパスへ載せる。
        compileClasspath += sourceSets["main"].output + sourceSets["test"].output
        runtimeClasspath += sourceSets["main"].output + sourceSets["test"].output
    }
}

// e2eTest の依存は test の依存（spring-boot-starter-test / testcontainers-postgresql 等）を引き継ぐ。
configurations["e2eTestImplementation"].extendsFrom(configurations["testImplementation"])

configurations["e2eTestRuntimeOnly"].extendsFrom(configurations["testRuntimeOnly"])

// CI 独立ジョブ専用のタスク。check / pre-push には意図的に載せない（速い内側ループを保つ）。
tasks.register<Test>("e2eTest") {
    description = "ブラックボックス API E2E テスト（RestTestClient。CI 独立ジョブ専用。check/pre-push には載せない）"
    group = "verification"
    testClassesDirs = sourceSets["e2eTest"].output.classesDirs
    classpath = sourceSets["e2eTest"].runtimeClasspath
    shouldRunAfter(tasks.named("test"))
}

// --- 繁殖サイクル replay ハーネス（帰納的検証・ゲート外） ---
// 専用ソースセットに隔離する。ArchUnit は src/test のみ走査、Kover は test タスク紐付けのため、
// replay は規約検査・カバレッジゲートのいずれの対象にもならない（探索的な replay がゲートを揺らさない）。
// PostgresContainerSupport（src/test）を再利用するため test の出力もクラスパスへ載せる。
sourceSets {
    create("replay") {
        compileClasspath += sourceSets["main"].output + sourceSets["test"].output
        runtimeClasspath += sourceSets["main"].output + sourceSets["test"].output
    }
}

configurations["replayImplementation"].extendsFrom(configurations["testImplementation"])

configurations["replayRuntimeOnly"].extendsFrom(configurations["testRuntimeOnly"])

// オンデマンド実行専用。check / pre-push には載せない（ゲート外）。
tasks.register<Test>("replay") {
    description = "実在馬フィクスチャを繁殖ワークフローへ流し込み突合レポートを生成する（ゲート外・オンデマンド）"
    group = "verification"
    testClassesDirs = sourceSets["replay"].output.classesDirs
    classpath = sourceSets["replay"].runtimeClasspath
    // キャッシュから復元するときも突合レポートを現在の出力先に揃える。
    val report = layout.buildDirectory.file("reports/replay/reconciliation.md").get().asFile
    outputs.file(report)
    systemProperty("replay.reportFile", report.absolutePath)
    shouldRunAfter(tasks.named("test"))
}

// --- DB スキーマドキュメント生成（tbls, #447） ---
// 専用ソースセットに隔離する（ArchUnit は src/test のみ走査、Kover は test タスク紐付けのため、
// 生成エントリポイントは規約検査・カバレッジゲートのいずれの対象にもならない）。
sourceSets {
    create("dbdoc") {
        compileClasspath += sourceSets["main"].output + sourceSets["test"].output
        runtimeClasspath += sourceSets["main"].output + sourceSets["test"].output
    }
}

// dbdoc の依存は test の依存（testcontainers-postgresql / flyway-database-postgresql 等）を引き継ぐ。
configurations["dbdocImplementation"].extendsFrom(configurations["testImplementation"])

configurations["dbdocRuntimeOnly"].extendsFrom(configurations["testRuntimeOnly"])

// tbls 1.94.5 は cwd の .tbls.yml を自動探索しないため、設定ファイルの絶対パスをシステムプロパティで
// 明示的に渡し、生成側が --config で読み込む。docPath（相対 dbdoc）が repo root 直下へ解決されるよう
// 作業ディレクトリも projectDir に固定する。
val tblsConfigFile = layout.projectDirectory.file(".tbls.yml").asFile

// tbls は mise(aqua backend) 管理で素の PATH に乗らないため、実行時 PATH の活性化に依存せず
// 確実に解決できるよう、設定時に `mise which tbls` で絶対パスを引き、システムプロパティ tbls.bin で
// 生成側へ渡す（CI は mise-action 活性化済み、ローカルは mise インストール済みなら解決できる）。
// providers.exec は Configuration Cache 互換。.get() は各 dbdoc タスクの構成時に評価し、
// tbls 解決が不要な `check` 等では `mise which tbls` が走らないようにする。
val tblsBin =
    providers.exec { commandLine("mise", "which", "tbls") }.standardOutput.asText.map(String::trim)

// dbdoc/ を再生成する（開発者が手動実行し差分をコミットする）。
tasks.register<JavaExec>("generateDbDoc") {
    description = "Testcontainers の PostgreSQL に Flyway を適用し tbls で dbdoc/ を再生成する"
    group = "documentation"
    classpath = sourceSets["dbdoc"].runtimeClasspath
    mainClass = "com.example.api.dbdoc.DbDocGeneratorKt"
    workingDir = layout.projectDirectory.asFile
    systemProperty("tbls.config", tblsConfigFile.absolutePath)
    systemProperty("tbls.bin", tblsBin.get())
    args("generate")
}

// dbdoc/ が最新か（tbls diff）とコメント規約（tbls lint）を検査する。
// `check` には載せない（Docker 依存の重いタスクを内側ループから外す）。CI 専用ジョブに加えて
// pre-push でも走らせる（#906。lefthook.yml の db-doc-check。glob は CI 側の paths と同じ集合）。
tasks.register<JavaExec>("checkDbDoc") {
    description = "tbls diff（ドキュメント鮮度）と tbls lint（コメント必須）でスキーマドリフト/規約を検査する"
    group = "verification"
    classpath = sourceSets["dbdoc"].runtimeClasspath
    mainClass = "com.example.api.dbdoc.DbDocGeneratorKt"
    workingDir = layout.projectDirectory.asFile
    systemProperty("tbls.config", tblsConfigFile.absolutePath)
    systemProperty("tbls.bin", tblsBin.get())
    args("check")
}

// ローカル開発の bootRun は local プロファイルで起動し、MCP アダプタ（#712）を有効にする。
// systemProperty ではなく args で渡すのは、openApi{} の customBootRun（下記）が args を
// 明示的に非空で構成しており（--server.port=8090）、springdoc-openapi-gradle-plugin は
// customBootRun 側の args が非空ならそちらで完全に置き換える実装のため、forked bootRun
// （OpenAPI 生成専用）へこの --spring.profiles.active=local が波及しない（実測済み）。
// systemProperty で渡すと customBootRun.systemProperties が未指定のときに
// bootRun.systemProperties へフォールバックする実装のため波及してしまう。
// args はコマンドラインプロパティ源として SPRING_PROFILES_ACTIVE 環境変数より優先されるため、
// 環境変数では上書きできない。置き換えたいときは
// `./gradlew bootRun --args='--spring.profiles.active=xxx'` を使う
// （Gradle の JavaExec の --args は設定済み args を丸ごと置き換える）。
tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
    args("--spring.profiles.active=local")
}

// --- OpenAPI 仕様の書き出しと lint（#327） ---
// generateOpenApiDocs はアプリを forked bootRun でバックグラウンド起動し、/v3/api-docs を
// build/openapi.json へ書き出す（出力先・ファイル名はプラグインのデフォルト）。datasource は
// ローカル bootRun と同じく spring-boot-docker-compose が compose.yaml の PostgreSQL を
// 自動供給する（Docker が必要）。生成物は build 成果物でありコミットしない（ADR-0054）。
// ローカル開発中のアプリ（8080）と衝突しないよう forked 起動は専用ポート 8090 を使う。
openApi {
    apiDocsUrl.set("http://localhost:8090/v3/api-docs")
    // CI のコールドスタート（PostgreSQL イメージ pull + Flyway 適用 + アプリ起動）を見込んで
    // デフォルト 30 秒から延長する。
    waitTimeInSeconds.set(120)
    customBootRun {
        // args を非空で構成すること自体が、bootRun 側の args（--spring.profiles.active=local）を
        // forked bootRun へ波及させない打ち消しになっている（打ち消しの仕組みの詳細は上の bootRun 側の
        // コメントを参照）。**ここを空にしてはいけない**: systemProperties へ移したり空にしたりすると、
        // local プロファイルが forked bootRun（OpenAPI 生成専用）へ静かに波及し、生成される openapi.json が
        // ローカル限定の状態（MCP 有効等）を反映してしまう。
        args.set(listOf("--server.port=8090"))
        // workingDir は指定しない。プラグイン 2.x は bootRun と同じくプロジェクトルートで起動するため、
        // spring-boot-docker-compose は compose.yaml をそのまま発見できる（1.9.0 では既定が
        // build/tmp/forkedSpringBootRun で、明示指定が要った）。
    }
}

// vacuum は mise(aqua backend) 管理で素の PATH に乗らないため、tbls（tblsBin）と同じ流儀で
// `mise which vacuum` により絶対パスを解決する（タスク実現時に評価され、不要なタスクでは走らない）。
val vacuumBin =
    providers
        .exec { commandLine("mise", "which", "vacuum") }
        .standardOutput
        .asText
        .map(String::trim)

// 生成済みの OpenAPI 仕様を vacuum で lint する。生成（アプリ起動・Docker 依存）が重いため
// check / pre-push には載せず、CI の独立ワークフロー（openapi-lint.yml）専用とする
// （checkDbDoc / e2eTest と同じ扱い。ADR-0054）。
tasks.register<Exec>("lintOpenApiDocs") {
    description = "OpenAPI 仕様を生成し vacuum で lint する（CI 専用。check には載せない）"
    group = "verification"
    dependsOn("generateOpenApiDocs")
    workingDir = layout.projectDirectory.asFile
    commandLine(
        vacuumBin.get(),
        "lint",
        "--ruleset",
        "config/vacuum/ruleset.yaml",
        "--ignore-file",
        "config/vacuum/ignore.yaml",
        "--ignore-polymorph-circle-ref",
        "--fail-severity",
        "warn",
        "--details",
        "--no-banner",
        openApi.outputDir.file(openApi.outputFileName).get().asFile,
    )
}
