/*
 * Copyright (c) 2026 Toast, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import com.google.common.truth.Truth.assertThat
import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.bcpg.PublicKeyPacket
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags
import org.bouncycastle.openpgp.PGPPublicKey
import org.bouncycastle.openpgp.PGPSecretKey
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPContentSignerBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPDigestCalculatorProviderBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPKeyPair
import org.bouncycastle.openpgp.operator.jcajce.JcePBESecretKeyEncryptorBuilder
import org.gradle.testkit.runner.TaskOutcome.SUCCESS
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyPairGenerator
import java.util.Date

private const val PGP_PASSWORD = "password"
private const val ARTIFACT = "example/fixture/1.0.0/fixture-1.0.0"
private const val MARKER = "example/plugin/example.plugin.gradle.plugin/1.0.0/example.plugin.gradle.plugin-1.0.0"

class ReleasePublishingTest {
    @TempDir
    lateinit var temp: File

    @Test
    fun `a signed release publishes publications that share artifacts`() {
        val repository = publishRelease()

        listOf("$ARTIFACT.jar", "$ARTIFACT-sources.jar", "$ARTIFACT-javadoc.jar", "$ARTIFACT.pom", "$MARKER.pom").forEach {
            assertThat(repository.resolve("$it.asc").exists()).isTrue()
        }
    }

    @Test
    fun `a release publishes the pom metadata Maven Central requires`() {
        val repository = publishRelease()

        listOf("$ARTIFACT.pom", "$MARKER.pom").forEach { pom ->
            val content = repository.resolve(pom).readText()

            listOf("<name>", "<description>", "<url>", "<licenses>", "<developers>", "<scm>").forEach {
                assertThat(content).contains(it)
            }
        }
    }

    private fun publishRelease(): File {
        val plugin =
            TaskFixture(temp.resolve("plugin").apply { mkdirs() }, temp.resolve("cache")).apply {
                buildScript(
                    """
                    plugins {
                        `java-gradle-plugin`
                        `maven-publish`
                    }

                    group = "example"
                    version = "1.0.0"

                    java {
                        withSourcesJar()
                        withJavadocJar()
                    }

                    gradlePlugin {
                        plugins {
                            create("fixture") {
                                id = "example.plugin"
                                implementationClass = "example.FixturePlugin"
                            }
                        }
                    }

                    enablePublishing(defaultJars = false)

                    publishing {
                        publications {
                            create<MavenPublication>("main") {
                                from(components["java"])
                            }
                        }
                    }
                    """.trimIndent(),
                    buildLogicClasspath
                )
            }

        assertThat(plugin.run("publishToIntegrationRepository", signingEnvironment())).isEqualTo(SUCCESS)

        return plugin.file("build/repos/integration")
    }
}

private fun signingEnvironment() =
    mapOf("PGP_KEY" to armoredSecretKey().lineSequence().joinToString("$"), "PGP_PASSWORD" to PGP_PASSWORD)

private fun armoredSecretKey(): String {
    val keyPair =
        JcaPGPKeyPair(
            PublicKeyPacket.VERSION_4,
            PGPPublicKey.RSA_GENERAL,
            KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair(),
            Date()
        )
    val sha1 = JcaPGPDigestCalculatorProviderBuilder().build().get(HashAlgorithmTags.SHA1)
    val secretKey =
        PGPSecretKey(
            PGPSignature.DEFAULT_CERTIFICATION,
            keyPair,
            "protokt build logic test",
            sha1,
            null,
            null,
            JcaPGPContentSignerBuilder(keyPair.publicKey.algorithm, HashAlgorithmTags.SHA256),
            JcePBESecretKeyEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256, sha1).build(PGP_PASSWORD.toCharArray())
        )

    return ByteArrayOutputStream().also { bytes -> ArmoredOutputStream(bytes).use(secretKey::encode) }.toString(Charsets.US_ASCII)
}
