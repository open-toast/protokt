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

package protokt.v1.codegen.generate

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.DOUBLE
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.U_LONG
import com.squareup.kotlinpoet.buildCodeBlock
import com.squareup.kotlinpoet.withIndent
import protokt.v1.codegen.util.Message

/**
 * How a generated message receives its field values and how large its methods may grow.
 *
 * A message normally takes one constructor parameter per field. The JVM allows 255 parameter slots per method and 64KB
 * of bytecode per method, so a message at or above [HOLDER_SLOT_THRESHOLD] slots instead takes a single private holder
 * and splits its per-field methods with [chunked].
 */
internal class MessageConstruction(
    private val msg: Message,
    properties: List<PropertyInfo>
) {
    val usesHolder =
        properties.sumOf { if (it.propertyType.copy(nullable = false) in TWO_SLOT_TYPES) 2 else 1 } >= HOLDER_SLOT_THRESHOLD

    private val holderClassName = msg.className.nestedClass("__Fields")

    private val names = properties.map { if (it.cachingInfo != null) "_${it.name}" else it.name } + "unknownFields"

    fun initializer(name: String, type: TypeName) =
        if (usesHolder) {
            CodeBlock.of("$HOLDER.%N%L", name, if (type.isNullable) "" else "!!")
        } else {
            CodeBlock.of("%N", name)
        }

    fun holderParameter() =
        ParameterSpec(HOLDER, holderClassName)

    fun holderType(properties: List<PropertySpec>) =
        TypeSpec.classBuilder(holderClassName)
            .addModifiers(KModifier.PRIVATE)
            .addProperties(
                properties.map {
                    PropertySpec.builder(it.name, it.type.copy(nullable = true)).mutable(true).initializer("null").build()
                }
            )
            .build()

    /**
     * Returns an expression constructing the message from one value per field, in field order, followed by its
     * unknown fields. The type that evaluates the expression must declare [Chunked.functions].
     */
    fun construct(values: List<CodeBlock>): Chunked {
        check(values.size == names.size)
        return if (usesHolder) {
            val fill =
                chunked(
                    "__fill",
                    names.zip(values).map { (name, value) -> CodeBlock.of("$HOLDER.%N = %L\n", name, value) },
                    { CodeBlock.of("%N($HOLDER)\n", it) }
                ) { chunk ->
                    addParameter(holderParameter())
                    chunk.forEach(::addCode)
                }
            Chunked(
                fill.functions,
                listOf(
                    buildCodeBlock {
                        add("%T(\n", msg.className)
                        withIndent {
                            add("%T().also { $HOLDER ->\n", holderClassName)
                            withIndent { fill.body.forEach(::add) }
                            add("}\n")
                        }
                        add(")")
                    }
                )
            )
        } else {
            Chunked(
                emptyList(),
                listOf(
                    buildCodeBlock {
                        add("%T(\n", msg.className)
                        withIndent {
                            values.dropLast(1).forEach { add("%L,\n", it) }
                            add("%L\n", values.last())
                        }
                        add(")")
                    }
                )
            )
        }
    }

    /**
     * Splits [blocks], one per field, into private functions named [name] plus an index and configured by
     * [function]. [Chunked.body] is then one [call] per function. A message without a holder keeps [blocks] as its
     * body.
     */
    fun chunked(
        name: String,
        blocks: List<CodeBlock>,
        call: (FunSpec) -> CodeBlock,
        function: FunSpec.Builder.(List<CodeBlock>) -> Unit
    ): Chunked =
        if (usesHolder) {
            val functions =
                blocks.chunked(CHUNK_SIZE).mapIndexed { index, chunk ->
                    FunSpec.builder("$name$index").addModifiers(KModifier.PRIVATE).apply { function(chunk) }.build()
                }
            Chunked(functions, functions.map(call))
        } else {
            Chunked(emptyList(), blocks)
        }
}

internal class Chunked(
    val functions: List<FunSpec>,
    val body: List<CodeBlock>
)

internal const val HOLDER_SLOT_THRESHOLD = 200

private const val CHUNK_SIZE = 100
private const val HOLDER = "__fields"

private val TWO_SLOT_TYPES = setOf(LONG, DOUBLE, U_LONG)
