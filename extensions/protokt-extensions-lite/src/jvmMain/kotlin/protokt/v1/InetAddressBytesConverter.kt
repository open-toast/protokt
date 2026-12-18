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

import java.net.InetAddress

@OnlyForUseByGeneratedProtoCode
object InetAddressBytesConverter : Converter<Bytes, InetAddress> {
    override val wireType = Bytes::class

    override val valueType = InetAddress::class

    override fun wrap(unwrapped: Bytes): InetAddress {
        require(unwrapped.isNotEmpty()) {
            "cannot unwrap absent InetAddress"
        }
        return InetAddress.getByAddress(unwrapped.bytes)
    }

    override fun unwrap(wrapped: InetAddress): Bytes =
        Bytes.from(wrapped.address)
}
