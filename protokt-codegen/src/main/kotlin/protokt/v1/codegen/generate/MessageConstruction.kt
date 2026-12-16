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

import com.squareup.kotlinpoet.BOOLEAN
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.DOUBLE
import com.squareup.kotlinpoet.FLOAT
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.U_INT
import com.squareup.kotlinpoet.U_LONG
import com.squareup.kotlinpoet.asTypeName
import com.squareup.kotlinpoet.buildCodeBlock
import com.squareup.kotlinpoet.withIndent
import protokt.v1.Bytes
import protokt.v1.LazyReference
import protokt.v1.UnknownFieldSet
import protokt.v1.codegen.util.Message

/**
 * How a generated message receives its field values.
 *
 * A message normally takes one constructor parameter per field. The JVM allows 255 parameter slots per method, so a
 * message at or above [HOLDER_SLOT_THRESHOLD] slots instead takes a single private holder that its builder and
 * deserializer fill.
 */
internal class MessageConstruction(
    private val msg: Message,
    properties: List<PropertyInfo>
) {
    private val fields = properties.map(::constructorField)

    val usesHolder = fields.sumOf { it.slots } >= HOLDER_SLOT_THRESHOLD

    private val holderClassName = msg.className.nestedClass(HOLDER_CLASS)

    fun initializer(property: PropertyInfo): CodeBlock {
        val field = constructorField(property)
        return if (usesHolder) {
            CodeBlock.of("%N.%N%L", HOLDER_PARAMETER, field.name, if (field.holderDereference) "!!" else "")
        } else {
            CodeBlock.of("%N", field.name)
        }
    }

    fun unknownFieldsInitializer() =
        if (usesHolder) {
            CodeBlock.of("%N.unknownFields", HOLDER_PARAMETER)
        } else {
            CodeBlock.of("unknownFields")
        }

    fun holderParameter() =
        ParameterSpec(HOLDER_PARAMETER, holderClassName)

    fun holderType() =
        TypeSpec.classBuilder(holderClassName)
            .addModifiers(KModifier.PRIVATE)
            .addProperties(
                fields.map {
                    PropertySpec.builder(it.name, it.holderType)
                        .mutable(true)
                        .initializer(it.holderDefault)
                        .build()
                }
            )
            .addProperty(
                PropertySpec.builder("unknownFields", UnknownFieldSet::class)
                    .mutable(true)
                    .initializer("%T.empty()", UnknownFieldSet::class)
                    .build()
            )
            .build()

    /**
     * Returns the functions that the expression from [construct] calls. They belong in the type that evaluates the
     * expression and read [values] from it.
     */
    fun constructFunctions(values: List<CodeBlock>): List<FunSpec> {
        check(values.size == fields.size)
        return if (usesHolder) {
            fields.zip(values).chunked(MEMBER_CHUNK_SIZE).mapIndexed { index, chunk ->
                FunSpec.builder("$FILL_CHUNK$index")
                    .addModifiers(KModifier.PRIVATE)
                    .addParameter(holderParameter())
                    .addCode(
                        buildCodeBlock {
                            chunk.forEach { (field, value) -> add("%N.%N = %L\n", HOLDER_PARAMETER, field.name, value) }
                        }
                    )
                    .build()
            }
        } else {
            emptyList()
        }
    }

    /**
     * Returns an expression constructing the message from one value per field, in field order, and [unknownFields].
     */
    fun construct(values: List<CodeBlock>, unknownFields: CodeBlock): CodeBlock {
        check(values.size == fields.size)
        return if (usesHolder) {
            buildCodeBlock {
                add("%T(\n", msg.className)
                withIndent {
                    add("%T().also { %N ->\n", holderClassName, HOLDER_PARAMETER)
                    withIndent {
                        fields.chunked(MEMBER_CHUNK_SIZE).indices.forEach {
                            add("$FILL_CHUNK$it(%N)\n", HOLDER_PARAMETER)
                        }
                        add("%N.unknownFields = %L\n", HOLDER_PARAMETER, unknownFields)
                    }
                    add("}\n")
                }
                add(")")
            }
        } else {
            buildCodeBlock {
                add("%T(\n", msg.className)
                withIndent {
                    values.forEach { add("%L,\n", it) }
                    add("%L\n", unknownFields)
                }
                add(")")
            }
        }
    }
}

internal class ConstructorField(
    val name: String,
    val type: TypeName
) {
    private val primitiveDefault = if (type.isNullable) null else PRIMITIVE_DEFAULTS[type]

    val slots = if (!type.isNullable && type in TWO_SLOT_TYPES) 2 else 1

    val holderType = if (primitiveDefault == null) type.copy(nullable = true) else type

    val holderDefault = CodeBlock.of(primitiveDefault ?: "null")

    val holderDereference = primitiveDefault == null && !type.isNullable
}

internal fun constructorField(property: PropertyInfo): ConstructorField {
    val caching = property.cachingInfo
    return when {
        caching != null -> {
            val wireTypeName =
                when (caching) {
                    is CachingFieldInfo.PlainString -> Bytes::class.asTypeName()
                    is CachingFieldInfo.Converted -> caching.wireTypeName
                }
            val lazyRefType =
                LazyReference::class.asTypeName().parameterizedBy(wireTypeName, property.propertyType.copy(nullable = false))
            ConstructorField("_${property.name}", if (caching.nullable) lazyRefType.copy(nullable = true) else lazyRefType)
        }

        property.generateNullableBackingProperty -> ConstructorField(property.name, property.propertyType.copy(nullable = true))

        else -> ConstructorField(property.name, property.propertyType)
    }
}

internal const val HOLDER_SLOT_THRESHOLD = 200
internal const val MEMBER_CHUNK_SIZE = 100

private const val HOLDER_CLASS = "__Fields"
private const val HOLDER_PARAMETER = "__fields"
private const val FILL_CHUNK = "__fill"

private val TWO_SLOT_TYPES = setOf(LONG, DOUBLE, U_LONG)

private val PRIMITIVE_DEFAULTS =
    mapOf(
        INT to "0",
        LONG to "0L",
        U_INT to "0u",
        U_LONG to "0uL",
        FLOAT to "0f",
        DOUBLE to "0.0",
        BOOLEAN to "false"
    )
