/*
 * Copyright (c) 2019 Toast, Inc.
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

import com.google.protobuf.DescriptorProtos
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.buildCodeBlock
import protokt.v1.codegen.generate.CodeGenerator.Context
import protokt.v1.codegen.generate.Deprecation.handleDeprecation
import protokt.v1.codegen.util.Enum

internal fun generateEnum(e: Enum, ctx: Context) =
    if (ctx.info.context.generateTypes && ctx.info.context.kotlinTarget.isPrimaryTarget) {
        EnumGenerator(e, ctx).generate()
    } else {
        null
    }

private class EnumGenerator(
    val e: Enum,
    val ctx: Context
) {
    private val enumPath = listOf(DescriptorProtos.DescriptorProto.ENUM_TYPE_FIELD_NUMBER, e.index)

    private val kindClassName = e.className.nestedClass("Kind")

    private val distinctValues = e.values.distinctBy { it.number }

    private val identifiers =
        e.values.associate { value ->
            var identifier = value.valueName
            while (identifier in RESERVED_IDENTIFIERS || (identifier != value.valueName && e.values.any { it.valueName == identifier })) {
                identifier += "_"
            }
            value.valueName to identifier
        }

    private fun identifier(value: Enum.Value) =
        identifiers.getValue(value.valueName)

    fun generate() =
        TypeSpec.classBuilder(e.className).apply {
            superclass(protokt.v1.Enum::class)
            addKDoc()
            handleDeprecation(e.options.default.deprecated == true, e.options.protokt.deprecationMessage)
            addConstructor()
            addKind()
            addDeserializer()
        }.build()

    private fun TypeSpec.Builder.addKDoc() {
        baseLocation(ctx, enumPath)
            ?.cleanDocumentation()
            ?.let { addKdoc(formatDoc(it)) }
    }

    private fun TypeSpec.Builder.addConstructor() {
        addProperty(constructorProperty("value", Int::class, true))
        addProperty(constructorProperty("name", String::class, true))
        addProperty(constructorProperty("kind", kindClassName, false))
        primaryConstructor(
            FunSpec.constructorBuilder()
                .addModifiers(KModifier.PRIVATE)
                .addParameter("value", Int::class)
                .addParameter("name", String::class)
                .addParameter("kind", kindClassName)
                .build()
        )
    }

    private fun TypeSpec.Builder.addKind() {
        addType(
            TypeSpec.enumBuilder(kindClassName).apply {
                distinctValues.forEach {
                    addEnumConstant(
                        identifier(it),
                        TypeSpec.anonymousClassBuilder().apply {
                            handleDeprecation(it.options.default.deprecated == true, it.options.protokt.deprecationMessage)
                        }.build()
                    )
                }
                addEnumConstant(UNRECOGNIZED)
            }.build()
        )
    }

    private fun valueProperty(value: Enum.Value) =
        PropertySpec.builder(identifier(value), e.className)
            .addAnnotation(JvmField::class)
            .initializer("%T(%L, %S, %T.%N)", e.className, value.number, value.valueName, kindClassName, identifier(value))
            .apply {
                kdoc(value)?.let(::addKdoc)
                if (value.options.default.deprecated == true) {
                    handleDeprecation(Deprecation.renderOptions(value.options.protokt.deprecationMessage.ifEmpty { "deprecated in proto" }))
                }
            }
            .build()

    private fun kdoc(value: Enum.Value) =
        baseLocation(ctx, enumPath + listOf(DescriptorProtos.EnumDescriptorProto.VALUE_FIELD_NUMBER, value.index))
            ?.cleanDocumentation()
            ?.let { formatDoc(it) }

    private fun TypeSpec.Builder.addDeserializer() {
        addType(
            TypeSpec.companionObjectBuilder()
                .addProperties(distinctValues.map(::valueProperty))
                .addProperties(
                    e.values.groupBy { it.number }.values.flatMap { values ->
                        val first = values.first()
                        values.drop(1).map { alias ->
                            PropertySpec.builder(identifier(alias), e.className)
                                .addAnnotation(JvmField::class)
                                .initializer("%N", identifier(first))
                                .apply {
                                    kdoc(alias)?.let(::addKdoc)
                                    if (alias.options.default.deprecated == true) {
                                        handleDeprecation(Deprecation.renderOptions(alias.options.protokt.deprecationMessage.ifEmpty { "deprecated in proto" }))
                                    }
                                }
                                .build()
                        }
                    }
                )
                .addFunction(
                    buildFunSpec("deserialize") {
                        addAnnotation(JvmStatic::class)
                        returns(e.className)
                        addParameter("value", Int::class)
                        addCode(
                            buildCodeBlock {
                                beginControlFlow("return when (value)")
                                distinctValues.forEach {
                                    addStatement("%L -> %N", it.number, identifier(it))
                                }
                                addStatement("else -> %T(value, %S, %T.%L)", e.className, UNRECOGNIZED, kindClassName, UNRECOGNIZED)
                                endControlFlowWithoutNewline()
                            }
                        )
                    }
                )
                .build()
        )
    }
}

private const val UNRECOGNIZED = "UNRECOGNIZED"

private val RESERVED_IDENTIFIERS = setOf("Kind", UNRECOGNIZED, "name", "ordinal", "entries", "value")
