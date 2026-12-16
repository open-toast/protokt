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

import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LambdaTypeName
import com.squareup.kotlinpoet.ParameterizedTypeName
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.asTypeName
import com.squareup.kotlinpoet.buildCodeBlock
import com.squareup.kotlinpoet.joinToCode
import protokt.v1.AbstractDeserializer
import protokt.v1.LazyReference
import protokt.v1.Reader
import protokt.v1.StringConverter
import protokt.v1.UnknownFieldSet
import protokt.v1.codegen.generate.CodeGenerator.Context
import protokt.v1.codegen.generate.Wrapper.interceptRead
import protokt.v1.codegen.generate.Wrapper.wrapField
import protokt.v1.codegen.generate.Wrapper.wrapped
import protokt.v1.codegen.util.Message
import protokt.v1.codegen.util.Oneof
import protokt.v1.codegen.util.StandardField
import protokt.v1.codegen.util.Tag
import protokt.v1.reflect.FieldType
import protokt.v1.reflect.FieldType.Enum
import protokt.v1.reflect.FieldType.SFixed32
import protokt.v1.reflect.FieldType.SFixed64
import protokt.v1.reflect.FieldType.SInt32
import protokt.v1.reflect.FieldType.SInt64
import protokt.v1.reflect.FieldType.UInt32
import protokt.v1.reflect.FieldType.UInt64

internal val READER = Reader::class.simpleName!!.lowercase()

internal fun generateDeserializer(msg: Message, ctx: Context, properties: List<PropertyInfo>, construction: MessageConstruction) =
    DeserializerGenerator(msg, ctx, properties, construction).generate()

private class DeserializerGenerator(
    private val msg: Message,
    private val ctx: Context,
    private val properties: List<PropertyInfo>,
    private val construction: MessageConstruction
) {
    private val decoderClassName = msg.deserializerClassName.nestedClass("__Decoder")

    fun generate(): TypeSpec {
        val deserializerInfo = deserializerInfo()

        return TypeSpec.companionObjectBuilder(msg.deserializerClassName.simpleName)
            .superclass(
                AbstractDeserializer::class
                    .asTypeName()
                    .parameterizedBy(msg.className)
            )
            .apply {
                if (construction.usesHolder) {
                    addType(decoder(deserializerInfo))
                    addFunction(chunkedDeserialize(deserializerInfo))
                } else {
                    addFunction(inlineDeserialize(deserializerInfo))
                }
            }
            .addFunction(
                buildFunSpec("invoke") {
                    addAnnotation(JvmStatic::class)
                    addModifiers(KModifier.OPERATOR)
                    returns(msg.className)
                    addParameter(
                        "dsl",
                        LambdaTypeName.get(
                            msg.builderClassName,
                            emptyList(),
                            Unit::class.asTypeName()
                        )
                    )
                    addStatement("return %T().apply(dsl).build()", msg.builderClassName)
                    build()
                }
            )
            .build()
    }

    private fun inlineDeserialize(deserializerInfo: List<DeserializerInfo>) =
        buildFunSpec("deserialize") {
            addModifiers(KModifier.OVERRIDE)
            addAnnotation(JvmStatic::class)
            addParameter(READER, Reader::class)
            returns(msg.className)
            if (properties.isNotEmpty()) {
                properties.forEach {
                    addStatement("var %L", declareDeserializeVar(it))
                }
            }
            addStatement("var·unknownFields:·%T?·=·null\n", UnknownFieldSet.Builder::class)
            beginControlFlow("while (true)")
            beginControlFlow("when ($READER.readTag())")
            addStatement("0u·->·return·%L", construct())
            deserializerInfo.forEach {
                addStatement(
                    "%Lu -> %N = %L",
                    it.tag,
                    it.fieldName,
                    it.value
                )
            }
            addStatement("else -> unknownFields =\n%L", unknownFieldBuilder())
            endControlFlow()
            endControlFlow()
        }

    private fun construct() =
        construction.construct(
            properties.map(::wrapDeserializedBuilderValueForConstructor),
            CodeBlock.of("%T.from(unknownFields)", UnknownFieldSet::class)
        )

    private fun unknownFieldBuilder() =
        buildCodeBlock {
            add("(unknownFields ?: %T.Builder())", UnknownFieldSet::class)
            beginControlFlow(".also")
            add("it.add($READER.readUnknown())\n")
            endControlFlowWithoutNewline()
        }

    private fun chunkedDeserialize(deserializerInfo: List<DeserializerInfo>) =
        buildFunSpec("deserialize") {
            addModifiers(KModifier.OVERRIDE)
            addAnnotation(JvmStatic::class)
            addParameter(READER, Reader::class)
            returns(msg.className)
            addStatement("val $DECODER = %T()", decoderClassName)
            beginControlFlow("while (true)")
            addStatement("val $TAG = $READER.readTag()")
            beginControlFlow("if ($TAG == 0u)")
            addStatement("return $DECODER.$DECODER_BUILD()")
            endControlFlow()
            val read =
                deserializerInfo.chunked(DECODER_CHUNK_SIZE).indices
                    .map { CodeBlock.of("$DECODER.$DECODER_READ$it($READER, $TAG)") }
                    .joinToCode(" || ")
            beginControlFlow("if (!(%L))", read)
            addStatement("$DECODER.$DECODER_UNKNOWN($READER)")
            endControlFlow()
            endControlFlow()
        }

    private fun decoder(deserializerInfo: List<DeserializerInfo>) =
        TypeSpec.classBuilder(decoderClassName)
            .addModifiers(KModifier.PRIVATE)
            .addProperties(
                properties.map {
                    PropertySpec.builder(it.name, deserializeType(it))
                        .mutable(true)
                        .initializer(deserializeVarInitialState(it))
                        .build()
                }
            )
            .addProperty(
                PropertySpec.builder("unknownFields", UnknownFieldSet.Builder::class.asTypeName().copy(nullable = true))
                    .mutable(true)
                    .initializer("null")
                    .build()
            )
            .addFunctions(
                deserializerInfo.chunked(DECODER_CHUNK_SIZE).mapIndexed { index, chunk ->
                    buildFunSpec("$DECODER_READ$index") {
                        addParameter(READER, Reader::class)
                        addParameter(TAG, UInt::class)
                        returns(Boolean::class)
                        beginControlFlow("when ($TAG)")
                        chunk.forEach {
                            addStatement("%Lu -> %N = %L", it.tag, it.fieldName, it.value)
                        }
                        addStatement("else -> return false")
                        endControlFlow()
                        addStatement("return true")
                    }
                }
            )
            .addFunction(
                buildFunSpec(DECODER_UNKNOWN) {
                    addParameter(READER, Reader::class)
                    addStatement("unknownFields =\n%L", unknownFieldBuilder())
                }
            )
            .addFunctions(construction.constructFunctions(properties.map(::wrapDeserializedBuilderValueForConstructor)))
            .addFunction(
                buildFunSpec(DECODER_BUILD) {
                    returns(msg.className)
                    addStatement("return %L", construct())
                }
            )
            .build()

    private fun declareDeserializeVar(p: PropertyInfo): CodeBlock {
        val initialState = deserializeVarInitialState(p)
        return if (p.fieldType == FieldType.Message || p.repeated || p.oneof || p.nullable || p.wrapped || p.cachingInfo != null) {
            CodeBlock.of("%N: %T = %L", p.name, deserializeType(p), initialState)
        } else {
            CodeBlock.of("%N = %L", p.name, initialState)
        }
    }

    private fun deserializeType(p: PropertyInfo): com.squareup.kotlinpoet.TypeName =
        when {
            p.repeatedCachingInfo != null -> {
                // ListBuilder stores Any? (LazyReference instances)
                listBuilderClassName
                    .parameterizedBy(com.squareup.kotlinpoet.ANY.copy(nullable = true))
                    .copy(nullable = true)
            }

            p.mapCachingInfo != null -> {
                // MapBuilder stores Any? keys and values (mix of LazyReference and plain)
                mapBuilderClassName
                    .parameterizedBy(
                        com.squareup.kotlinpoet.ANY.copy(nullable = true),
                        com.squareup.kotlinpoet.ANY.copy(nullable = true)
                    )
                    .copy(nullable = true)
            }

            p.repeated || p.isMap -> {
                val baseType = p.deserializeType as ParameterizedTypeName
                if (p.isMap) {
                    mapBuilderClassName
                        .parameterizedBy(baseType.typeArguments)
                        .copy(nullable = true)
                } else {
                    listBuilderClassName
                        .parameterizedBy(baseType.typeArguments)
                        .copy(nullable = true)
                }
            }

            else -> p.deserializeType
        }

    private class DeserializerInfo(
        val tag: UInt,
        val fieldName: String,
        val value: CodeBlock
    )

    private fun cachingInfoForField(field: StandardField): CachingFieldInfo? =
        properties.firstOrNull { it.name == field.fieldName }?.cachingInfo

    private fun propertyForField(field: StandardField): PropertyInfo? =
        properties.firstOrNull { it.name == field.fieldName }

    private fun deserializerInfo(): List<DeserializerInfo> =
        msg.flattenedSortedFields().flatMap { (field, oneOf) ->
            field.tagList.map { tag ->
                val cachingInfo = if (oneOf == null) cachingInfoForField(field) else null
                val prop = if (oneOf == null) propertyForField(field) else null
                DeserializerInfo(
                    tag.value,
                    oneOf?.fieldName ?: field.fieldName,
                    when {
                        oneOf != null -> oneofDes(oneOf, field)

                        cachingInfo != null -> cachingDeserialize(cachingInfo, field)

                        prop?.repeatedCachingInfo != null ->
                            repeatedCachingDeserialize(prop.repeatedCachingInfo, field, tag is Tag.Packed)

                        prop?.mapCachingInfo != null ->
                            mapCachingDeserialize(prop.mapCachingInfo, field)

                        else -> deserialize(field, ctx, tag is Tag.Packed)
                    }
                )
            }
        }

    private fun cachingDeserialize(info: CachingFieldInfo, field: StandardField) =
        when (info) {
            is CachingFieldInfo.PlainString -> CodeBlock.of("%T.readValidatedBytes($READER)", StringConverter::class)
            is CachingFieldInfo.Converted -> CodeBlock.of("$READER.%L", field.readFn())
        }

    private fun repeatedCachingDeserialize(
        info: RepeatedCachingInfo,
        field: StandardField,
        packed: Boolean
    ): CodeBlock {
        val converterRef = when (info) {
            is RepeatedCachingInfo.PlainString -> CodeBlock.of("%T", StringConverter::class)
            is RepeatedCachingInfo.Converted -> CodeBlock.of("%T", info.converterClassName)
        }
        val readExpr = when (info) {
            is RepeatedCachingInfo.PlainString ->
                CodeBlock.of("%T.readValidatedBytes($READER)", StringConverter::class)

            is RepeatedCachingInfo.Converted ->
                CodeBlock.of("$READER.%L", field.readFn())
        }

        return buildCodeBlock {
            add("\n(%N ?: %M())", field.fieldName, listBuilderFactory)
            beginControlFlow(".apply")
            beginControlFlow("$READER.readRepeated($packed)")
            add("add(%T(%L, %L))\n", LazyReference::class, readExpr, converterRef)
            endControlFlow()
            endControlFlowWithoutNewline()
        }
    }

    private fun mapCachingDeserialize(info: MapCachingInfo, field: StandardField): CodeBlock {
        val read = CodeBlock.of("$READER.%L", interceptRead(field, field.readFn()))

        return buildCodeBlock {
            add("\n(%N ?: %M())", field.fieldName, mapBuilderFactory)
            beginControlFlow(".apply")
            beginControlFlow("$READER.readRepeated(false)")
            add(read)
            beginControlFlow(".let")
            // Wrap value in LazyReference if needed
            val valueExpr = if (info.valueWrapped) {
                CodeBlock.of(
                    "%T(it.value, %T)",
                    LazyReference::class,
                    info.valueConverterClassName!!
                )
            } else {
                CodeBlock.of("it.value")
            }
            add("put(it.key, %L)\n", valueExpr)
            endControlFlow()
            endControlFlow()
            endControlFlowWithoutNewline()
        }
    }

    private val StandardField.tagList
        get() =
            tag.let {
                if (repeated) {
                    // For repeated fields, catch the other (packed or non-packed)
                    // possibility.
                    keepIfDifferent(
                        it,
                        if (packed) {
                            Tag.Unpacked(number, type.wireType)
                        } else {
                            Tag.Packed(number)
                        }
                    )
                } else {
                    listOf(it)
                }
            }.sorted()

    private fun keepIfDifferent(tag: Tag, other: Tag) =
        if (tag.value == other.value) {
            listOf(tag)
        } else {
            listOf(tag, other)
        }

    private fun Message.flattenedSortedFields() =
        fields.flatMap {
            when (it) {
                is StandardField -> listOf(FlattenedField(it))
                is Oneof -> it.fields.map { f -> FlattenedField(f, it) }
            }
        }.sortedBy { it.field.number }

    private data class FlattenedField(
        val field: StandardField,
        val oneof: Oneof? = null
    )

    private fun oneofDes(f: Oneof, ff: StandardField) =
        if (ff.type == FieldType.String && !ff.wrapped) {
            CodeBlock.of(
                "%T(%T(%T.readValidatedBytes($READER), %T))",
                f.qualify(ff),
                LazyReference::class,
                StringConverter::class,
                StringConverter::class
            )
        } else {
            CodeBlock.of("%T(%L)", f.qualify(ff), deserialize(ff, ctx))
        }
}

internal fun deserialize(f: StandardField, ctx: Context, packed: Boolean = false): CodeBlock {
    val read = CodeBlock.of("$READER.%L", interceptRead(f, f.readFn()))
    val wrappedRead = wrapField(f, ctx, read) ?: read

    return when {
        f.isMap -> deserializeMap(f, read)

        f.repeated ->
            buildCodeBlock {
                add("\n(%N ?: %M())", f.fieldName, listBuilderFactory)
                beginControlFlow(".apply")
                beginControlFlow("$READER.readRepeated($packed)")
                add("add(%L)\n", wrappedRead)
                endControlFlow()
                endControlFlowWithoutNewline()
            }

        else -> wrappedRead
    }
}

private fun deserializeMap(f: StandardField, read: CodeBlock): CodeBlock =
    buildCodeBlock {
        add("\n(%N ?: %M())", f.fieldName, mapBuilderFactory)
        beginControlFlow(".apply")
        beginControlFlow("$READER.readRepeated(false)")
        add(read)
        beginControlFlow(".let")
        add("put(%L, %L)\n", CodeBlock.of("it.key"), CodeBlock.of("it.value"))
        endControlFlow()
        endControlFlow()
        endControlFlowWithoutNewline()
    }

internal fun StandardField.readFn() =
    when (type) {
        SFixed32 -> CodeBlock.of("readSFixed32()")

        SFixed64 -> CodeBlock.of("readSFixed64()")

        SInt32 -> CodeBlock.of("readSInt32()")

        SInt64 -> CodeBlock.of("readSInt64()")

        UInt32 -> CodeBlock.of("readUInt32()")

        UInt64 -> CodeBlock.of("readUInt64()")

        // by default for DOUBLE we get readDouble, for BOOL we get readBool(), etc.
        else -> buildCodeBlock {
            add("read${type::class.simpleName}(")
            if (type == Enum || type == FieldType.Message) {
                add("%T", className)
            }
            add(")")
        }
    }

private const val DECODER = "__decoder"
private const val DECODER_READ = "__read"
private const val DECODER_UNKNOWN = "__readUnknown"
private const val DECODER_BUILD = "__build"
private const val DECODER_CHUNK_SIZE = 100
private const val TAG = "__tag"
