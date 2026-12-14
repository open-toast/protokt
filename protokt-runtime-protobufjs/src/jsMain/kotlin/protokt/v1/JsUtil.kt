/*
 * Copyright (c) 2022 Toast, Inc.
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

package protokt.v1

import org.khronos.webgl.Int8Array
import org.khronos.webgl.Uint8Array

internal fun Uint8Array.asByteArray() =
    Int8Array(buffer, byteOffset, length).unsafeCast<ByteArray>()

internal fun ByteArray.asUint8Array() =
    Uint8Array(
        unsafeCast<Int8Array>().buffer,
        unsafeCast<Int8Array>().byteOffset,
        unsafeCast<Int8Array>().length,
    )

internal fun BytesSlice.asUint8Array() =
    Uint8Array(
        array.unsafeCast<Int8Array>().buffer,
        array.unsafeCast<Int8Array>().byteOffset + offset,
        length,
    )

internal fun protobufjsLong(long: Long): dynamic {
    val ret = js("{}")
    ret.low = long.toInt()
    ret.high = long.shr(32).toInt()
    return ret
}

internal fun Long.Companion.fromProtobufJsLong(l: dynamic): Long =
    if (l.low == null || l.high == null) {
        (l as Int).toLong()
    } else {
        val low = l.low as Int
        val high = l.high as Int
        (high.toLong() shl 32) + (low.toLong() and 0xffffffffL)
    }

fun configureLong() {
    if (!configuredLong) {
        configuredLong = true
        js("var Long = require(\"long\")")
        js("var protobuf = require(\"protobufjs/light\")")
        js("protobuf.util.Long = Long")
        js("protobuf.configure()")
    }
}

private var configuredLong = false
