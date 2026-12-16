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

internal class ProtoktReader(
    private val buf: ByteArray,
    private var pos: Int = 0,
    private var limit: Int = buf.size
) : Reader {
    private var _lastTag: Int = 0
    private var messageDepth: Int = 0

    override val lastTag: UInt
        get() = _lastTag.toUInt()

    internal fun isAtEnd() =
        pos == limit

    override fun readTag(): UInt {
        if (pos >= limit) {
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
        validateUtf8(buf, pos, pos + length)
        val s = buf.decodeToString(pos, pos + length)
        pos += length
        return s
    }

    override fun readUInt64(): ULong =
        readRawVarint64()

    override fun readBytes(): Bytes {
        val length = readRawVarint32()
        checkLength(length)
        val bytes = buf.copyOfRange(pos, pos + length)
        pos += length
        return Bytes(bytes)
    }

    override fun readBytesSlice(): BytesSlice {
        val length = readRawVarint32()
        checkLength(length)
        val slice = BytesSlice(buf, pos, length)
        pos += length
        return slice
    }

    override fun readRepeated(packed: Boolean, acc: Reader.() -> Unit) {
        if (!packed || WireFormat.getTagWireType(_lastTag) != WireFormat.WIRETYPE_LENGTH_DELIMITED) {
            acc(this)
        } else {
            val length = readRawVarint32()
            checkLength(length)
            val oldLimit = limit
            limit = pos + length
            try {
                while (pos < limit) {
                    acc(this)
                }
            } finally {
                limit = oldLimit
            }
        }
    }

    override fun <T : Message> readMessage(m: Deserializer<T>): T {
        protoktCheck(messageDepth < WireFormat.DEFAULT_RECURSION_LIMIT) { WireFormat.TOO_MANY_LEVELS_OF_NESTING }
        messageDepth++
        try {
            val length = readRawVarint32()
            checkLength(length)
            val oldLimit = limit
            limit = pos + length
            try {
                val result = m.deserialize(this)
                protoktRequire(pos == limit) { WireFormat.MESSAGE_NOT_FULLY_CONSUMED }
                return result
            } finally {
                limit = oldLimit
            }
        } finally {
            messageDepth--
        }
    }

    private fun checkLength(length: Int) {
        protoktCheck(length >= 0) { WireFormat.NEGATIVE_SIZE }
        protoktCheck(length <= limit - pos) { WireFormat.TRUNCATED_MESSAGE }
    }

    private fun checkAvailable(size: Int) {
        protoktCheck(limit - pos >= size) { WireFormat.TRUNCATED_MESSAGE }
    }

    private fun readRawTag(): Int {
        var result = 0
        for (shift in 0..21 step 7) {
            checkAvailable(1)
            val b = buf[pos++].toInt()
            result = result or ((b and 0x7f) shl shift)
            if (b and 0x80 == 0) {
                return result
            }
        }
        checkAvailable(1)
        val b = buf[pos++].toInt()
        protoktCheck(b and 0x80 == 0) { WireFormat.MALFORMED_VARINT }
        protoktCheck(b and 0x70 == 0) { WireFormat.TAG_TOO_LARGE }
        return result or (b shl 28)
    }

    private fun readRawVarint32(): Int {
        var result = 0
        var shift = 0
        while (shift < 32) {
            checkAvailable(1)
            val b = buf[pos++].toInt()
            result = result or ((b and 0x7f) shl shift)
            if (b and 0x80 == 0) {
                return result
            }
            shift += 7
        }
        // discard upper bits for oversized varints
        repeat(5) {
            checkAvailable(1)
            val b = buf[pos++].toInt()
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
            val b = buf[pos++].toInt()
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
        val b0 = buf[pos++].toInt() and 0xff
        val b1 = buf[pos++].toInt() and 0xff
        val b2 = buf[pos++].toInt() and 0xff
        val b3 = buf[pos++].toInt() and 0xff
        return (b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)).toUInt()
    }

    private fun readFixed64Bits(): ULong {
        checkAvailable(8)
        val b0 = buf[pos++].toLong() and 0xff
        val b1 = buf[pos++].toLong() and 0xff
        val b2 = buf[pos++].toLong() and 0xff
        val b3 = buf[pos++].toLong() and 0xff
        val b4 = buf[pos++].toLong() and 0xff
        val b5 = buf[pos++].toLong() and 0xff
        val b6 = buf[pos++].toLong() and 0xff
        val b7 = buf[pos++].toLong() and 0xff
        return (
            b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24) or
                (b4 shl 32) or (b5 shl 40) or (b6 shl 48) or (b7 shl 56)
            ).toULong()
    }
}
