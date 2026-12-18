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

import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import protokt.v1.google.protobuf.Duration as ProtobufDuration

/**
 * Converts `google.protobuf.Duration` to [Duration]. [Duration] keeps nanosecond precision only up to about 146 years,
 * so behavior is undefined for longer durations with a sub-millisecond part.
 */
object KotlinDurationConverter : Converter<ProtobufDuration, Duration> {
    override val wireType = ProtobufDuration::class

    override val valueType = Duration::class

    override fun wrap(unwrapped: ProtobufDuration): Duration {
        val seconds = unwrapped.seconds
        val nanos = unwrapped.nanos
        require(nanos in -MAX_NANOS..MAX_NANOS) { "Duration nanos out of range: $nanos" }
        require(seconds == 0L || nanos == 0 || (seconds < 0) == (nanos < 0)) {
            "Duration seconds and nanos have different signs: $seconds, $nanos"
        }
        return seconds.seconds + nanos.nanoseconds
    }

    override fun unwrap(wrapped: Duration) =
        wrapped.toComponents { seconds, nanoseconds ->
            ProtobufDuration {
                this.seconds = seconds
                nanos = nanoseconds
            }
        }
}

private const val MAX_NANOS = 999_999_999
