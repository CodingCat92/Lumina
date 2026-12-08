plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(17) }
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    testImplementation(kotlin("test-junit"))
}
 tasks.test { testLogging { events("passed", "skipped", "failed") } }

tasks.register<JavaExec>("exportDemo") {
    dependsOn(tasks.classes)
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("it.lumina.domain.ExportDemoKt")
    args(rootProject.layout.projectDirectory.dir("demo").asFile.absolutePath)
}
