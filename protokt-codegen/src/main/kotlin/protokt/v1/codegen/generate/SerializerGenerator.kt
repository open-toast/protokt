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
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.asTypeName
import com.squareup.kotlinpoet.buildCodeBlock
import protokt.v1.Bytes
import protokt.v1.LazyConvertingList
import protokt.v1.LazyConvertingMap
import protokt.v1.Writer
import protokt.v1.codegen.generate.CodeGenerator.Context
import protokt.v1.codegen.generate.Wrapper.interceptTypeName
import protokt.v1.codegen.generate.Wrapper.interceptValueAccess
import protokt.v1.codegen.generate.Wrapper.wrapped
import protokt.v1.codegen.util.Message
import protokt.v1.codegen.util.Oneof
import protokt.v1.codegen.util.StandardField
import protokt.v1.reflect.FieldType

internal val WRITER = Writer::class.simpleName!!.lowercase()

private const val SERIALIZE_CHUNK = "__serialize"

internal fun generateSerializer(
    msg: Message,
    properties: List<PropertySpec>,
    ctx: Context,
    propertyInfoList: List<PropertyInfo> = emptyList(),
    chunked: Boolean = false
) =
    SerializerGenerator(msg, properties, ctx, propertyInfoList, chunked).generate()

private class SerializerGenerator(
    private val msg: Message,
    private val properties: List<PropertySpec>,
    private val ctx: Context,
    private val propertyInfoList: List<PropertyInfo>,
    private val chunked: Boolean
) {
    private fun propertyInfoForField(f: StandardField): PropertyInfo? =
        propertyInfoList.firstOrNull { it.name == f.fieldName }

    fun generate(): List<FunSpec> {
        val fieldSerializations =
            msg.mapFields(
                ctx,
                properties,
                true,
                { f, p ->
                    val propInfo = propertyInfoForField(f)
                    when {
                        propInfo?.repeatedCachingInfo != null ->
                            serializeRepeatedCaching(f, p, propInfo.repeatedCachingInfo)

                        propInfo?.mapCachingInfo != null ->
                            serializeMapCaching(f, p, propInfo.mapCachingInfo)

                        else -> serialize(f, ctx, p)
                    }
                },
                { oneof, std, p -> serialize(std, ctx, p, oneof) }
            )

        val chunks = if (chunked) fieldSerializations.chunked(MEMBER_CHUNK_SIZE) else emptyList()

        return chunks.mapIndexed { index, chunk ->
            buildFunSpec("$SERIALIZE_CHUNK$index") {
                addModifiers(KModifier.PRIVATE)
                addParameter(WRITER, Writer::class)
                chunk.forEach(::addCode)
            }
        } +
            buildFunSpec("serialize") {
                addModifiers(KModifier.OVERRIDE)
                addParameter(WRITER, Writer::class)
                if (chunks.isEmpty()) {
                    fieldSerializations.forEach(::addCode)
                } else {
                    chunks.indices.forEach { addStatement("$SERIALIZE_CHUNK$it($WRITER)") }
                }
                addCode("$WRITER.writeUnknown(unknownFields)")
            }
    }

    private fun repeatedWireTypeName(info: RepeatedCachingInfo) =
        when (info) {
            is RepeatedCachingInfo.PlainString -> Bytes::class.asTypeName()
            is RepeatedCachingInfo.Converted -> info.wireTypeName
        }

    private fun serializeRepeatedCaching(
        f: StandardField,
        p: PropertySpec,
        info: RepeatedCachingInfo
    ): CodeBlock =
        buildCodeBlock {
            val wireType = repeatedWireTypeName(info)
            beginControlFlow("if (%N.isNotEmpty())", p)
            add("@%T(\"UNCHECKED_CAST\")\n", Suppress::class)
            if (f.packed) {
                add("(%N as %T<%T, %T>).let·{·list·->\n", p, LazyConvertingList::class, wireType, com.squareup.kotlinpoet.ANY)
                indent()
                add("$WRITER.writeTag(${f.tag.value}u).%L(%L.toUInt())\n", Writer::writeUInt32.name, f.wireElementsSize())
                add("list.wireForEach·{·$WRITER.%L·}\n", f.write(CodeBlock.of("it")))
                unindent()
                add("}\n")
            } else {
                add("(%N as %T<%T, %T>).wireForEach·{·", p, LazyConvertingList::class, wireType, com.squareup.kotlinpoet.ANY)
                add("$WRITER.writeTag(${f.tag.value}u).%L·}\n", f.write(CodeBlock.of("it")))
            }
            endControlFlowWithoutNewline()
        }

    private fun mapWireKeyType(f: StandardField, info: MapCachingInfo) =
        info.keyWireTypeName ?: f.mapKey.interceptTypeName(ctx)

    private fun mapWireValueType(f: StandardField, info: MapCachingInfo) =
        info.valueWireTypeName ?: f.mapValue.interceptTypeName(ctx)

    private fun serializeMapCaching(
        f: StandardField,
        p: PropertySpec,
        info: MapCachingInfo
    ): CodeBlock =
        buildCodeBlock {
            val wireKeyType = mapWireKeyType(f, info)
            val wireValueType = mapWireValueType(f, info)
            beginControlFlow("if (%N.isNotEmpty())", p)
            add("@%T(\"UNCHECKED_CAST\")\n", Suppress::class)
            add("(%N as %T<%T, %T>).wireEntryForEach<%T, %T>·{·wireK,·wireV·->\n", p, LazyConvertingMap::class, com.squareup.kotlinpoet.ANY, com.squareup.kotlinpoet.ANY, wireKeyType, wireValueType)
            indent()
            add("$WRITER.writeTag(${f.tag.value}u).write(%T(wireK, wireV))\n", f.className)
            unindent()
            add("}\n")
            endControlFlowWithoutNewline()
        }
}

internal fun serialize(
    f: StandardField,
    ctx: Context,
    p: PropertySpec,
    o: Oneof? = null,
    mapEntry: Boolean = false
): CodeBlock {
    val fieldAccess =
        if (o == null) {
            interceptValueAccess(
                f,
                ctx,
                if (f.repeated) {
                    CodeBlock.of("it")
                } else {
                    CodeBlock.of("%N", p)
                }
            )
        } else if (f.type == FieldType.String && !f.wrapped) {
            CodeBlock.of("%N.%N.wireValue()", o.fieldName, "_${f.fieldName}")
        } else {
            interceptValueAccess(f, ctx, CodeBlock.of("%N.%N", o.fieldName, f.fieldName))
        }

    return when {
        f.repeated && f.packed -> buildCodeBlock {
            addNamed(
                "$WRITER.writeTag(${f.tag.value}u)" +
                    ".%writeUInt32:L(%elementsSize:L.toUInt())\n",
                mapOf(
                    "writeUInt32" to Writer::writeUInt32.name,
                    "elementsSize" to f.elementsSize()
                )
            )
            add("%N.forEach·{·$WRITER.%L·}", p, f.write(CodeBlock.of("it")))
        }

        f.isMap -> buildCodeBlock {
            beginControlFlow("%N.entries.forEach", p)
            add(
                "$WRITER.writeTag(${f.tag.value}u).write(%L)\n",
                f.boxMap()
            )
            endControlFlowWithoutNewline()
        }

        f.repeated -> buildCodeBlock {
            addNamed(
                "%name:N.forEach·{·" +
                    "$WRITER.writeTag(${f.tag.value}u).%write:L·}",
                mapOf(
                    "name" to p,
                    "write" to f.write(fieldAccess)
                )
            )
        }

        !mapEntry && p.name == "_${f.fieldName}" && o == null -> buildCodeBlock {
            add(
                "$WRITER.writeTag(${f.tag.value}u).%L",
                f.write(CodeBlock.of("%N.wireValue()", p))
            )
        }

        else -> buildCodeBlock {
            add(
                "$WRITER.writeTag(${f.tag.value}u).%L",
                f.write(fieldAccess)
            )
        }
    }
}

private fun StandardField.boxMap() =
    CodeBlock.of(
        "%T(%L, %L)",
        className,
        CodeBlock.of("it.key"),
        CodeBlock.of("it.value")
    )

private fun StandardField.write(value: CodeBlock) =
    CodeBlock.of("%L(%L)", type.writeFn, value)
