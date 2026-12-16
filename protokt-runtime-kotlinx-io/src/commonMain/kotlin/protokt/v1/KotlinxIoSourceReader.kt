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

package protokt.v1

import kotlinx.io.Source
import kotlinx.io.readByteArray
import kotlinx.io.readIntLe
import kotlinx.io.readLongLe

@OptIn(OnlyForUseByGeneratedProtoCode::class)
internal class KotlinxIoSourceReader(
    private val source: Source
) : Reader {
    private var _lastTag: Int = 0
    private var messageDepth: Int = 0
    private var bytesRead: Long = 0
    private var currentLimit: Long = Long.MAX_VALUE

    override val lastTag: UInt
        get() = _lastTag.toUInt()

    override fun readTag(): UInt {
        if (bytesRead >= currentLimit || !source.request(1)) {
            _lastTag = 0
            return 0u
        }
        _lastTag = readRawTag()
        protoktCheck(_lastTag != 0 && WireFormat.getTagFieldNumber(_lastTag) != 0) { "Invalid tag: $_lastTag" }
        return _lastTag.toUInt()
    }

    override fun readFixed32(): UInt =
        readFixed32Bits()

    override fun readFixed64(): ULong =
        readFixed64Bits()

    override fun readString(): String {
        val length = readRawVarint32()
        checkLength(length)
        return decodeUtf8(readSourceByteArray(length))
    }

    override fun readUInt64(): ULong =
        readRawVarint64()

    override fun readBytes(): Bytes {
        val length = readRawVarint32()
        checkLength(length)
        return Bytes(readSourceByteArray(length))
    }

    override fun readBytesSlice(): BytesSlice {
        val length = readRawVarint32()
        checkLength(length)
        val bytes = readSourceByteArray(length)
        return BytesSlice(bytes, 0, length)
    }

    override fun readRepeated(packed: Boolean, acc: Reader.() -> Unit) {
        if (!packed || WireFormat.getTagWireType(_lastTag) != WireFormat.WIRETYPE_LENGTH_DELIMITED) {
            acc(this)
        } else {
            val length = readRawVarint32()
            checkLength(length)
            val oldLimit = currentLimit
            currentLimit = bytesRead + length
            try {
                while (bytesRead < currentLimit) {
                    acc(this)
                }
            } finally {
                currentLimit = oldLimit
            }
        }
    }

    override fun <T : Message> readMessage(m: Deserializer<T>): T {
        protoktCheck(messageDepth < WireFormat.DEFAULT_RECURSION_LIMIT) { WireFormat.TOO_MANY_LEVELS_OF_NESTING }
        messageDepth++
        try {
            val length = readRawVarint32()
            checkLength(length)
            val oldLimit = currentLimit
            currentLimit = bytesRead + length
            try {
                val result = m.deserialize(this)
                protoktRequire(bytesRead == currentLimit) { WireFormat.MESSAGE_NOT_FULLY_CONSUMED }
                return result
            } finally {
                currentLimit = oldLimit
            }
        } finally {
            messageDepth--
        }
    }

    private fun checkLength(length: Int) {
        protoktCheck(length >= 0) { WireFormat.NEGATIVE_SIZE }
        protoktCheck(length <= currentLimit - bytesRead) { WireFormat.TRUNCATED_MESSAGE }
        protoktCheck(source.request(length.toLong())) { WireFormat.TRUNCATED_MESSAGE }
    }

    private fun checkAvailable(size: Int) {
        protoktCheck(currentLimit - bytesRead >= size) { WireFormat.TRUNCATED_MESSAGE }
        protoktCheck(source.request(size.toLong())) { WireFormat.TRUNCATED_MESSAGE }
    }

    private fun readSourceByte(): Byte {
        bytesRead++
        return source.readByte()
    }

    private fun readSourceByteArray(length: Int): ByteArray {
        bytesRead += length
        return source.readByteArray(length)
    }

    private fun readRawTag(): Int {
        var result = 0
        for (shift in 0..21 step 7) {
            checkAvailable(1)
            val b = readSourceByte().toInt()
            result = result or ((b and 0x7f) shl shift)
            if (b and 0x80 == 0) {
                return result
            }
        }
        checkAvailable(1)
        val b = readSourceByte().toInt()
        protoktCheck(b and 0x80 == 0) { WireFormat.MALFORMED_VARINT }
        protoktCheck(b and 0x70 == 0) { WireFormat.TAG_TOO_LARGE }
        return result or (b shl 28)
    }

    private fun readRawVarint32(): Int {
        var result = 0
        var shift = 0
        while (shift < 32) {
            checkAvailable(1)
            val b = readSourceByte().toInt()
            result = result or ((b and 0x7f) shl shift)
            if (b and 0x80 == 0) {
                return result
            }
            shift += 7
        }
        // discard upper bits for oversized varints
        repeat(5) {
            checkAvailable(1)
            val b = readSourceByte().toInt()
            if (b and 0x80 == 0) {
                return result
            }
        }
        throw ProtoktDecodeException(WireFormat.MALFORMED_VARINT)
    }

    private fun readRawVarint64(): ULong {
        var result = 0UL
        var shift = 0
        while (shift < 64) {
            checkAvailable(1)
            val b = readSourceByte().toInt()
            result = result or ((b.toLong() and 0x7f).toULong() shl shift)
            if (b and 0x80 == 0) {
                return result
            }
            shift += 7
        }
        throw ProtoktDecodeException(WireFormat.MALFORMED_VARINT)
    }

    private fun readFixed32Bits(): UInt {
        checkAvailable(4)
        bytesRead += 4
        return source.readIntLe().toUInt()
    }

    private fun readFixed64Bits(): ULong {
        checkAvailable(8)
        bytesRead += 8
        return source.readLongLe().toULong()
    }
}
