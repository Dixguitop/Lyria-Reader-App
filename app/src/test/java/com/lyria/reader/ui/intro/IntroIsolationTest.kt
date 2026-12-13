package com.lyria.reader.ui.intro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Garantiza que las imágenes de introducción solo se referencian desde `ui/intro`.
 * Los tests de Gradle se ejecutan con el directorio de trabajo en `app/`.
 */
class IntroIsolationTest {
    private val main = File("src/main")

    @Test fun introImagesAreReferencedOnlyInsideIntroPackage() {
        assertTrue("No se encuentra src/main (cwd=${File(".").absolutePath})", main.isDirectory)
        val offenders = main.walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "xml") }
            .filterNot { it.invariantSeparatorsPath.contains("/ui/intro/") }
            .filter { Regex("intro_\\d+").containsMatchIn(it.readText()) }
            .map { it.path }
            .toList()
        assertTrue("Referencias a intro_* fuera de ui/intro: $offenders", offenders.isEmpty())
    }

    @Test fun everyIntroResourceIsRegisteredExactlyOnce() {
        val files = File("src/main/res/drawable-nodpi").listFiles { f -> f.name.startsWith("intro_") }.orEmpty()
        val source = File("src/main/java/com/lyria/reader/ui/intro/IntroImages.kt").readText()
        assertTrue(files.isNotEmpty())
        files.forEach { f ->
            val name = f.nameWithoutExtension
            assertEquals("$name debe aparecer una vez en IntroImages", 1, Regex("R\\.drawable\\.$name,").findAll(source).count())
        }
        assertEquals(files.size, Regex("R\\.drawable\\.intro_\\d+").findAll(source).count())
    }

    @Test fun introAssetsDoNotLeakIntoOtherDrawableNames() {
        val others = File("src/main/res").walkTopDown().filter { it.isFile && !it.name.startsWith("intro_") }
        assertTrue(others.none { it.name.contains("intro") })
    }
}
