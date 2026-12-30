plugins { id("org.jetbrains.kotlin.jvm") }
kotlin { jvmToolchain(17) }
tasks.register<JavaExec>("coreCheck") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("CoreCheckKt")
}
