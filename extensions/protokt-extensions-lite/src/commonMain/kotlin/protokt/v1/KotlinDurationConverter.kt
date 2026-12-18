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

object KotlinDurationConverter : Converter<ProtobufDuration, Duration> {
    override val wireType = ProtobufDuration::class

    override val valueType = Duration::class

    override fun wrap(unwrapped: ProtobufDuration): Duration {
        val duration = unwrapped.seconds.seconds + unwrapped.nanos.nanoseconds
        require(unwrap(duration) == unwrapped) { "Duration cannot be represented exactly as a kotlin.time.Duration: $unwrapped" }
        return duration
    }

    override fun unwrap(wrapped: Duration) =
        wrapped.toComponents { seconds, nanoseconds ->
            ProtobufDuration {
                this.seconds = seconds
                nanos = nanoseconds
            }
        }
}
