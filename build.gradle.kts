plugins {
    java
}

group = "day.pithos"
version = "0.1.0"

val paperApi = "io.papermc.paper:paper-api:26.4.1.build.90-beta"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly(paperApi)

    testImplementation(paperApi)
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xlint:all,-processing,-classfile")
    }

    compileTestJava {
        options.encoding = "UTF-8"
    }

    processResources {
        val properties = mapOf("version" to project.version)
        inputs.properties(properties)
        filesMatching("plugin.yml") {
            expand(properties)
        }
        // 同梱するのは公開用のサンプルだけ。ローカルの skins.json は含めない
        from("skins.example.json") {
            rename { "skins.json" }
        }
    }

    jar {
        // リリースの添付ファイル名を版によらず同じにする
        archiveVersion = ""
    }

    test {
        useJUnitPlatform()
    }
}
