// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Test

class PreviewSensorFallbackTest {
    @Test fun noSensor() {
        check(registerPreviewSensor(emptyList<String>()){error("unexpected register")}==null)
    }

    @Test fun preferredAvailable() {
        val calls=mutableListOf<String>();check(registerPreviewSensor(listOf("full","game")){calls+=it;true}=="full");check(calls==listOf("full"))
    }

    @Test fun fallbackOnFalse() {
        val calls=mutableListOf<String>();check(registerPreviewSensor(listOf("full","game")){calls+=it;it=="game"}=="game");check(calls==listOf("full","game"))
    }

    @Test fun fallbackOnSecurityFailure() {
        check(registerPreviewSensor(listOf("full","game")){if(it=="full")throw SecurityException();true}=="game")
    }

    @Test fun allRejected() {
        check(registerPreviewSensor(listOf("full","game")){false}==null)
    }

    @Test fun deduplicateCandidates() {
        val calls=mutableListOf<String>();check(registerPreviewSensor(listOf("full","full","game")){calls+=it;false}==null);check(calls==listOf("full","game"))
    }

    @Test fun gameOnly() {
        check(registerPreviewSensor(listOf("game")){true}=="game")
    }

    @Test fun allDenied() {
        check(registerPreviewSensor(listOf("full","game")){throw SecurityException()}==null)
    }
}
