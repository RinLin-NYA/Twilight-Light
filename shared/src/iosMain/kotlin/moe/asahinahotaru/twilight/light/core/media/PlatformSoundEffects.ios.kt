/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.media

import platform.AudioToolbox.AudioServicesPlaySystemSound

actual fun getPlatformSoundEffects(): PlatformSoundEffectsEngine = IosSoundEffectsEngine

private object IosSoundEffectsEngine : PlatformSoundEffectsEngine {
    override fun playPcm16Mono(pcmSamples: ShortArray, sampleRateHz: Int) {
        AudioServicesPlaySystemSound(1007u)
    }
}
