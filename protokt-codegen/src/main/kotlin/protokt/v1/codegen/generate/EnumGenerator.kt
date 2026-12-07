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
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.asTypeName
import com.squareup.kotlinpoet.buildCodeBlock
import protokt.v1.EnumDeserializer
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

    fun generate() =
        TypeSpec.classBuilder(e.className).apply {
            addModifiers(KModifier.SEALED)
            superclass(protokt.v1.Enum::class)
            addKDoc()
            handleDeprecation(e.options.default.deprecated == true, e.options.protokt.deprecationMessage)
            addConstructor()
            addEnumValues()
            addDeserializer()
        }.build()

    private fun TypeSpec.Builder.addKDoc() {
        baseLocation(ctx, enumPath)
            ?.cleanDocumentation()
            ?.let { addKdoc(formatDoc(it)) }
    }

    private fun TypeSpec.Builder.addKDoc(value: Enum.Value) =
        apply {
            baseLocation(ctx, enumPath + listOf(DescriptorProtos.EnumDescriptorProto.VALUE_FIELD_NUMBER, value.index))
                ?.cleanDocumentation()
                ?.let { addKdoc(formatDoc(it)) }
        }

    private fun TypeSpec.Builder.addConstructor() {
        addProperty(constructorProperty("value", Int::class, true))
        addProperty(constructorProperty("name", String::class, true))
        primaryConstructor(
            FunSpec.constructorBuilder()
                .addParameter("value", Int::class)
                .addParameter("name", String::class)
                .build()
        )
    }

    private fun TypeSpec.Builder.addEnumValues() {
        addTypes(
            e.values.distinctBy { it.number }.map {
                TypeSpec.objectBuilder(it.valueName).apply {
                    superclass(e.className)
                    addKDoc(it)
                    addSuperclassConstructorParameter(it.number.toString())
                    addSuperclassConstructorParameter("\"${it.valueName}\"")
                    handleDeprecation(it.options.default.deprecated == true, it.options.protokt.deprecationMessage)
                }.build()
            }
        )
        addType(
            TypeSpec.classBuilder("UNRECOGNIZED")
                .superclass(e.className)
                .addSuperclassConstructorParameter("value")
                .addSuperclassConstructorParameter("\"UNRECOGNIZED\"")
                .primaryConstructor(
                    FunSpec.constructorBuilder()
                        .addModifiers(KModifier.INTERNAL)
                        .addParameter("value", Int::class)
                        .build()
                )
                .build()
        )
    }

    private fun TypeSpec.Builder.addDeserializer() {
        addType(
            TypeSpec.companionObjectBuilder(e.deserializerClassName.simpleName)
                .addSuperinterface(
                    EnumDeserializer::class
                        .asTypeName()
                        .parameterizedBy(e.className)
                )
                .addProperties(
                    e.values.groupBy { it.number }.values.flatMap { values ->
                        val first = values.first()
                        values.drop(1).map { alias ->
                            PropertySpec.builder(alias.valueName, e.className.nestedClass(first.valueName))
                                .getter(FunSpec.getterBuilder().addStatement("return %N", first.valueName).build())
                                .apply {
                                    baseLocation(ctx, enumPath + listOf(DescriptorProtos.EnumDescriptorProto.VALUE_FIELD_NUMBER, alias.index))
                                        ?.cleanDocumentation()
                                        ?.let { addKdoc(formatDoc(it)) }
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
                        addModifiers(KModifier.OVERRIDE)
                        returns(e.className)
                        addParameter("value", Int::class)
                        addCode(
                            buildCodeBlock {
                                beginControlFlow("return when (value)")
                                e.values.distinctBy { it.number }.forEach {
                                    addStatement("%L -> %N", it.number, it.valueName)
                                }
                                addStatement("else -> UNRECOGNIZED(value)")
                                endControlFlowWithoutNewline()
                            }
                        )
                    }
                )
                .build()
        )
    }
}
