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

private const val MAX_TAG_BYTES = 5

/**
 * Reads a tag from a varint of at most five bytes supplied by [nextByte] and rejects values that do not fit in 32
 * bits.
 */
internal inline fun readTag(nextByte: () -> Int): UInt {
    var tag = 0
    for (shift in 0..21 step 7) {
        val b = nextByte()
        tag = tag or ((b and 0x7f) shl shift)
        if (b and 0x80 == 0) {
            return checkedTag(tag)
        }
    }
    val b = nextByte()
    protoktCheck(b and 0x80 == 0) { WireFormat.MALFORMED_VARINT }
    protoktCheck(b and 0x70 == 0) { WireFormat.TAG_TOO_LARGE }
    return checkedTag(tag or (b shl 28))
}

/**
 * Validates a tag that a reader decoded as a 64-bit varint spanning [bytesRead] bytes.
 */
internal fun checkedTag(tag: Long, bytesRead: Int): UInt {
    protoktCheck(bytesRead <= MAX_TAG_BYTES) { WireFormat.MALFORMED_VARINT }
    protoktCheck(tag ushr 32 == 0L) { WireFormat.TAG_TOO_LARGE }
    return checkedTag(tag.toInt())
}

internal fun checkedTag(tag: Int): UInt {
    protoktCheck(tag ushr 3 != 0) { "Invalid tag: $tag" }
    return tag.toUInt()
}
