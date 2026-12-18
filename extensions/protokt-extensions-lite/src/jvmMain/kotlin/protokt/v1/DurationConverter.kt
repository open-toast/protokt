/*
 * Copyright (c) 2023 Toast, Inc.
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

object DurationConverter : Converter<protokt.v1.google.protobuf.Duration, java.time.Duration> {
    override val wireType = protokt.v1.google.protobuf.Duration::class

    override val valueType = java.time.Duration::class

    override fun wrap(unwrapped: protokt.v1.google.protobuf.Duration): java.time.Duration {
        val seconds = unwrapped.seconds
        val nanos = unwrapped.nanos
        require(nanos in -MAX_NANOS..MAX_NANOS) { "Duration nanos out of range: $nanos" }
        require(seconds == 0L || nanos == 0 || (seconds < 0) == (nanos < 0)) {
            "Duration seconds and nanos have different signs: $seconds, $nanos"
        }
        require(unwrapped.unknownFields.isEmpty()) { "cannot wrap a Duration with unknown fields" }
        return java.time.Duration.ofSeconds(seconds, nanos.toLong())
    }

    override fun unwrap(wrapped: java.time.Duration): protokt.v1.google.protobuf.Duration {
        val borrow = wrapped.seconds < 0 && wrapped.nano > 0
        return protokt.v1.google.protobuf.Duration {
            seconds = if (borrow) wrapped.seconds + 1 else wrapped.seconds
            nanos = if (borrow) wrapped.nano - NANOS_PER_SECOND else wrapped.nano
        }
    }
}

private const val MAX_NANOS = 999_999_999
private const val NANOS_PER_SECOND = 1_000_000_000
