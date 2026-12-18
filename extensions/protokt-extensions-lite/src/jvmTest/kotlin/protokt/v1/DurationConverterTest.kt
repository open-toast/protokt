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

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import protokt.v1.google.protobuf.Duration as ProtobufDuration

class DurationConverterTest {
    @Test
    fun `a negative fractional duration has same-signed seconds and nanos`() {
        val converted = DurationConverter.unwrap(Duration.ofMillis(-500))

        assertThat(converted.seconds).isEqualTo(0)
        assertThat(converted.nanos).isEqualTo(-500_000_000)
    }

    @Test
    fun `a negative duration over one second has same-signed seconds and nanos`() {
        val converted = DurationConverter.unwrap(Duration.ofMillis(-1500))

        assertThat(converted.seconds).isEqualTo(-1)
        assertThat(converted.nanos).isEqualTo(-500_000_000)
    }

    @Test
    fun `whole negative and positive durations are unchanged`() {
        assertThat(DurationConverter.unwrap(Duration.ofSeconds(-2))).isEqualTo(protobufDuration(-2, 0))
        assertThat(DurationConverter.unwrap(Duration.ofMillis(1500))).isEqualTo(protobufDuration(1, 500_000_000))
    }

    @Test
    fun `durations round trip`() {
        listOf(Duration.ofMillis(-500), Duration.ofMillis(-1500), Duration.ofNanos(-1), Duration.ofSeconds(Long.MIN_VALUE, 1), Duration.ZERO)
            .forEach { assertThat(DurationConverter.wrap(DurationConverter.unwrap(it))).isEqualTo(it) }
    }
}

private fun protobufDuration(seconds: Long, nanos: Int) =
    ProtobufDuration {
        this.seconds = seconds
        this.nanos = nanos
    }
