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

import protokt.v1.google.protobuf.Timestamp
import kotlin.time.Instant

object KotlinInstantConverter : Converter<Timestamp, Instant> {
    override val wireType = Timestamp::class

    override val valueType = Instant::class

    override fun wrap(unwrapped: Timestamp): Instant {
        require(unwrapped.nanos in 0..MAX_NANOS) { "Timestamp nanos out of range: ${unwrapped.nanos}" }
        return Instant.fromEpochSeconds(unwrapped.seconds, unwrapped.nanos)
    }

    override fun unwrap(wrapped: Instant) =
        Timestamp {
            seconds = wrapped.epochSeconds
            nanos = wrapped.nanosecondsOfSecond
        }
}

private const val MAX_NANOS = 999_999_999
