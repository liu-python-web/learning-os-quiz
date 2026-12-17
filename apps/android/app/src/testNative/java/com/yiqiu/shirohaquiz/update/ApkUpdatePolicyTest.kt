package com.yiqiu.shirohaquiz.update

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ApkUpdatePolicyTest {
    private val installed = ApkIdentity("com.learningos.quiz", 18, setOf("a"), 26)
    private val next = installed.copy(versionCode = 19)

    @Test fun samePackageWithExactSignerAndHigherCodeIsEligible() {
        assertNull(ApkUpdatePolicy.evaluate(installed, next, 34))
    }

    @Test fun differentPackagesAndNonIncreasingCodesAreRejected() {
        assertEquals(UpdateRejection.DifferentPackage,
            ApkUpdatePolicy.evaluate(installed, next.copy(packageName = "com.learningos.quiz.web"), 34))
        assertEquals(UpdateRejection.NotNewer,
            ApkUpdatePolicy.evaluate(installed, next.copy(versionCode = 17), 34))
        assertEquals(UpdateRejection.NotNewer, ApkUpdatePolicy.evaluate(installed, installed, 34))
    }

    @Test fun signaturesMustBeTheExactNonemptySet() {
        for (wrong in listOf(emptySet(), setOf("b"), setOf("a", "b"))) {
            assertEquals(UpdateRejection.DifferentSignature,
                ApkUpdatePolicy.evaluate(installed, next.copy(certificateDigests = wrong), 34))
        }
        val multiple = installed.copy(certificateDigests = linkedSetOf("a", "b"))
        assertNull(ApkUpdatePolicy.evaluate(
            multiple, next.copy(certificateDigests = linkedSetOf("b", "a")), 34
        ))
    }

    @Test fun newMinimumSdkCannotExceedDeviceSdk() {
        assertEquals(UpdateRejection.UnsupportedAndroid,
            ApkUpdatePolicy.evaluate(installed, next.copy(minSdkVersion = 35), 34))
    }

    @Test fun digestInputMayBeBlankOrOneHexDigestOnly() {
        val expected = "a".repeat(64)
        assertNull(ApkUpdatePolicy.expectedDigest("  "))
        assertEquals(expected, ApkUpdatePolicy.expectedDigest("  ${expected.uppercase()}\n"))
        assertEquals(UpdateRejection.BadExpectedDigest, assertThrows(UpdateRejected::class.java) {
            ApkUpdatePolicy.expectedDigest("-".repeat(64))
        }.reason)
    }

    @Test fun streamHashCoversExactlyTheStagedBytes() {
        val staged = ByteArrayOutputStream()
        val bytes = "abc".toByteArray()
        val actual = ApkUpdatePolicy.copyAndDigest(ByteArrayInputStream(bytes), staged, limit = 3)
        val expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertArrayEquals(bytes, staged.toByteArray())
        assertEquals(expected, actual)
        ApkUpdatePolicy.verifyDigest(expected, actual)
        assertEquals(UpdateRejection.DigestMismatch, assertThrows(UpdateRejected::class.java) {
            ApkUpdatePolicy.verifyDigest(expected, ApkUpdatePolicy.sha256("abC".toByteArray()))
        }.reason)
    }

    @Test fun emptyAndOversizeStreamsCannotBePresentedToTheInstaller() {
        assertEquals(UpdateRejection.NotApk, assertThrows(UpdateRejected::class.java) {
            ApkUpdatePolicy.copyAndDigest(ByteArrayInputStream(byteArrayOf()))
        }.reason)
        assertEquals(UpdateRejection.TooLarge, assertThrows(UpdateRejected::class.java) {
            ApkUpdatePolicy.copyAndDigest(ByteArrayInputStream(byteArrayOf(1, 2, 3)), limit = 2)
        }.reason)
    }
}
