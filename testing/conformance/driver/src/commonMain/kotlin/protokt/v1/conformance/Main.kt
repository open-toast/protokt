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

package protokt.v1.conformance

import protokt.v1.AbstractDeserializer
import protokt.v1.Bytes
import protokt.v1.Collections
import protokt.v1.Deserializer
import protokt.v1.Extension
import protokt.v1.ExtensionCodecs
import protokt.v1.KnownExtension
import protokt.v1.Message
import protokt.v1.OnlyForUseByGeneratedProtoCode
import protokt.v1.Reader
import protokt.v1.conformance.ConformanceRequest.Payload.ProtobufPayload
import protokt.v1.conformance.ConformanceResponse.Result
import protokt.v1.protobuf_test_messages.editions.TestAllTypesEdition2023
import protokt.v1.protobuf_test_messages.proto2.TestAllTypesProto2
import protokt.v1.protobuf_test_messages.proto3.TestAllTypesProto3
import protokt.v1.validateExtensions
import protokt.v1.protobuf_test_messages.editions.proto3.TestAllTypesProto3 as TestAllTypesEditionProto3

@OptIn(OnlyForUseByGeneratedProtoCode::class)
fun main() =
    Platform.runBlockingMain {
        val builderResult = Collections.listBuilder<Any>().build()
        Platform.printErr("protoktCollectionFactory=${Platform.className(builderResult)}")
        lateinit var codecReader: Any
        object : AbstractDeserializer<Message>() {
            override fun deserialize(reader: Reader): Message {
                codecReader = reader
                return ConformanceRequest {}
            }
        }.deserialize(byteArrayOf())
        Platform.printErr("protoktCodec=${Platform.className(codecReader)}")
        Platform.printErr("protoktStreaming=${Platform.streaming}")
        while (true) {
            val request = Platform.readMessageFromStdIn(ConformanceRequest) ?: break

            Platform.writeToStdOut(
                ConformanceResponse {
                    result =
                        when (val result = request.flatMap(::processRequest)) {
                            is Stop -> result.result
                            is Proceed -> result.value
                        }
                }.serialize()
            )
        }
    }

private fun processRequest(request: ConformanceRequest): ConformanceStepResult<Result> {
    val skipReason = skipReason(request)
    if (skipReason != null) {
        // Platform.printErr("Received unsupported request for message type ${request.messageType}: $skipReason")
        return ConformanceStepResult.skip()
    }

    val deserializer = deserializerFor(request.messageType.orEmpty())
        ?: return ConformanceStepResult.skip()

    return when (val payload = request.payload) {
        is ProtobufPayload -> Platform.deserializeProtobuf(payload.protobufPayload.bytes, deserializer)
        else -> ConformanceStepResult.skip()
    }.flatMap(::validateKnownExtensions).flatMap {
        when (request.requestedOutputFormat) {
            WireFormat.PROTOBUF -> Platform.serializeProtobuf(it).map(Result::ProtobufPayload)
            else -> ConformanceStepResult.skip()
        }
    }
}

private val edition2023Extensions: List<KnownExtension<TestAllTypesEdition2023>> =
    listOf(
        Extension<TestAllTypesEdition2023, Int>(120u, ExtensionCodecs.int32),
        Extension<TestAllTypesEdition2023, String>(133u, ExtensionCodecs.string),
        Extension<TestAllTypesEdition2023, Bytes>(134u, ExtensionCodecs.bytes)
    )

private fun validateKnownExtensions(message: Message): ConformanceStepResult<Message> =
    try {
        if (message is TestAllTypesEdition2023) {
            message.validateExtensions(edition2023Extensions)
        }
        Proceed(message)
    } catch (t: Throwable) {
        Stop(Result.ParseError(t.stackTraceToString()))
    }

private fun deserializerFor(messageType: String): Deserializer<out Message>? =
    when (messageType) {
        "protobuf_test_messages.proto3.TestAllTypesProto3" -> TestAllTypesProto3
        "protobuf_test_messages.proto2.TestAllTypesProto2" -> TestAllTypesProto2
        "protobuf_test_messages.editions.proto3.TestAllTypesProto3" -> TestAllTypesEditionProto3
        "protobuf_test_messages.editions.TestAllTypesEdition2023" -> TestAllTypesEdition2023
        else -> null
    }

private val supportedMessageTypes =
    setOf(
        "protobuf_test_messages.proto3.TestAllTypesProto3",
        "protobuf_test_messages.proto2.TestAllTypesProto2",
        "protobuf_test_messages.editions.proto3.TestAllTypesProto3",
        "protobuf_test_messages.editions.TestAllTypesEdition2023"
    )

private fun skipReason(request: ConformanceRequest): SkipReason? =
    when {
        request.messageType !in supportedMessageTypes ->
            SkipReason.UNSUPPORTED_MESSAGE_TYPE

        request.requestedOutputFormat != WireFormat.PROTOBUF ->
            SkipReason.UNSUPPORTED_OUTPUT_FORMAT

        else ->
            null
    }

private enum class SkipReason {
    UNSUPPORTED_MESSAGE_TYPE,
    UNSUPPORTED_OUTPUT_FORMAT
}

internal sealed class ConformanceStepResult<T> {
    fun <R> map(action: (T) -> R) =
        when (this) {
            is Proceed<T> -> Proceed(action(value))
            is Stop<T> -> Stop(result)
        }

    fun <R> flatMap(action: (T) -> ConformanceStepResult<R>) =
        when (this) {
            is Proceed<T> -> action(value)
            is Stop<T> -> Stop(result)
        }

    companion object {
        fun <T> skip() =
            Stop<T>(Result.Skipped("unsupported request"))
    }
}

internal class Proceed<T>(
    val value: T
) : ConformanceStepResult<T>()

internal class Stop<T>(
    val result: Result
) : ConformanceStepResult<T>()
