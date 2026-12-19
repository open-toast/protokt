/*
 * Copyright (c) 2024 Toast, Inc.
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

package protokt.v1.buf.validate.conformance

import buf.validate.conformance.harness.Harness.TestConformanceRequest
import buf.validate.conformance.harness.Harness.TestConformanceResponse
import buf.validate.conformance.harness.Harness.TestResult
import build.buf.protovalidate.Config
import build.buf.protovalidate.exceptions.CompilationException
import build.buf.protovalidate.exceptions.ExecutionException
import build.buf.validate.ValidateProto
import build.buf.validate.Violations
import com.google.protobuf.Descriptors
import com.google.protobuf.ExtensionRegistry
import protokt.v1.Message
import protokt.v1.ProtobufJavaCodec
import protokt.v1.ProtoktRuntime
import protokt.v1.buf.validate.Validator

object Main {
    @JvmStatic
    fun main(args: Array<String>) {
        ProtoktRuntime.configure(ProtobufJavaCodec)
        val extensionRegistry = ExtensionRegistry.newInstance()
        extensionRegistry.add(ValidateProto.message)
        extensionRegistry.add(ValidateProto.field)
        extensionRegistry.add(ValidateProto.oneof)
        val request = TestConformanceRequest.parseFrom(System.`in`, extensionRegistry)
        testConformance(request).writeTo(System.out)
    }

    private fun testConformance(request: TestConformanceRequest): TestConformanceResponse {
        val fileDescriptors = parseFileDescriptors(request.fdset)
        val descriptorMap = parse(fileDescriptors)
        val validator =
            Validator(
                Config.newBuilder()
                    .setTypeRegistry(createTypeRegistry(fileDescriptors))
                    .setExtensionRegistry(createExtensionRegistry(fileDescriptors))
                    .setEnableNativeRules(System.getenv("ENABLE_NATIVE_RULES")?.toBooleanStrictOrNull() ?: true)
                    .build()
            )
        loadValidDescriptors(validator, descriptorMap.values)
        return TestConformanceResponse
            .newBuilder()
            .putAllResults(
                request.casesMap.mapValues { (_, value) ->
                    testCase(validator, descriptorMap, value)
                }
            )
            .build()
    }

    private fun loadValidDescriptors(validator: Validator, descriptors: Iterable<Descriptors.Descriptor>) {
        descriptors.forEach {
            try {
                validator.load(it)
            } catch (_: CompilationException) {
                // leave failures for later; they trigger specific conformance results
            }
        }
    }

    private fun testCase(
        validator: Validator,
        fileDescriptors: Map<String, Descriptors.Descriptor>,
        testCase: com.google.protobuf.Any
    ): TestResult {
        val urlParts = testCase.typeUrl.split('/', limit = 2)
        val fullName = urlParts[urlParts.size - 1]
        val descriptor = fileDescriptors[fullName] ?: return unexpected("Unable to find descriptor $fullName")

        try {
            validator.load(descriptor)
        } catch (e: CompilationException) {
            return TestResult.newBuilder().setCompilationError(e.message).build()
        }

        val message =
            try {
                DynamicConcreteMessageDeserializer.parse(fullName, testCase.value)
            } catch (e: Exception) {
                return unexpected("failed to parse test case $fullName")
            }

        return validate(validator, message)
    }

    private fun validate(validator: Validator, message: Message) =
        try {
            val result = validator.validate(message)
            if (result.isSuccess) {
                TestResult.newBuilder().setSuccess(true).build()
            } else {
                TestResult.newBuilder()
                    .setValidationError(
                        Violations.newBuilder()
                            .addAllViolations(result.toProto().violationsList)
                            .build()
                    )
                    .build()
            }
        } catch (e: CompilationException) {
            TestResult.newBuilder().setCompilationError(e.message).build()
        } catch (e: ExecutionException) {
            TestResult.newBuilder().setRuntimeError(e.message).build()
        } catch (e: Exception) {
            unexpected("unknown error: $e")
        }

    private fun unexpected(message: String) =
        TestResult.newBuilder().setUnexpectedError(message).build()
}
