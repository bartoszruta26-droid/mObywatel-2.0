// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Test

class PreviewMotionSessionTest {
    @Test fun inactiveIgnoresSamples() {
        check(PreviewMotionSession().sample(1f,2f,1)==null)
    }

    @Test fun successfulRegistrationEnablesSamples() {
        val s=PreviewMotionSession();check(s.start{true});check(s.sample(10f,20f,1)==PreviewTilt())
    }

    @Test fun failedRegistrationIgnoresSamples() {
        val s=PreviewMotionSession();check(!s.start{false});check(s.sample(10f,20f,1)==null)
    }

    @Test fun duplicateStartDoesNotRegisterTwice() {
        val s=PreviewMotionSession(); var n=0; check(s.start{n++;true});check(s.start{n++;true});check(n==1)
    }

    @Test fun stopUnregistersOnlyOnce() {
        val s=PreviewMotionSession(); var n=0;s.start{true};s.stop{n++};s.stop{n++};check(n==1)
    }

    @Test fun failedRegistrationDoesNotUnregister() {
        val s=PreviewMotionSession();s.start{false};s.stop{error("unregister after failed register")}
    }

    @Test fun queuedSamplesAfterStopIgnored() {
        val s=PreviewMotionSession();s.start{true};s.sample(0f,0f,1);s.stop{};check(s.sample(5f,5f,100_000_001)==null)
    }

    @Test fun resumeHasFreshAnchor() {
        val s=PreviewMotionSession();s.start{true};s.sample(0f,0f,1);s.sample(10f,10f,100_000_001);s.stop{};s.start{true};check(s.sample(45f,35f,200_000_001)==PreviewTilt())
    }

    @Test fun retryAfterFalseRegistration() {
        val s=PreviewMotionSession();check(!s.start{false});check(s.start{true});check(s.sample(45f,35f,1)==PreviewTilt())
    }

    @Test fun stopClosesSessionBeforeUnregister() {
        val s=PreviewMotionSession();s.start{true};s.stop{check(s.sample(0f,0f,1)==null)}
    }
}
