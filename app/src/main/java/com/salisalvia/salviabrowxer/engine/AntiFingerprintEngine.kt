package com.salisalvia.salviabrowxer.engine

/**
 * Per-session anti-fingerprinting script inspired by Brave farbling.
 *
 * Adds deterministic, subtle LSB noise to canvas readouts and AudioBuffer reads per session
 * and normalizes high-entropy navigator signals (`hardwareConcurrency`, `deviceMemory`) while
 * leaving visual rendering and login/CAPTCHA flows intact.
 */
object AntiFingerprintEngine {
    fun buildScript(sessionSeed: Int): String {
        val noise = ((sessionSeed and 0x7FFF) % 5) + 1
        return """
            (function() {
                if (window.__salviaAntiFp) return;
                window.__salviaAntiFp = true;
                try {
                    const seed = $noise;
                    // Normalize coarse hardware signals
                    Object.defineProperty(navigator, 'hardwareConcurrency', { get: () => 4, configurable: true });
                    if ('deviceMemory' in navigator) {
                        Object.defineProperty(navigator, 'deviceMemory', { get: () => 4, configurable: true });
                    }
                    // Subtle deterministic canvas fingerprint noise on readback
                    const origGetImageData = CanvasRenderingContext2D.prototype.getImageData;
                    CanvasRenderingContext2D.prototype.getImageData = function() {
                        const data = origGetImageData.apply(this, arguments);
                        if (data && data.data && data.data.length >= 4) {
                            const stride = Math.max(4, Math.floor(data.data.length / 32) * 4);
                            for (let i = 0; i < data.data.length; i += stride) {
                                data.data[i] = (data.data[i] ^ (seed & 1));
                            }
                        }
                        return data;
                    };
                    // Subtle deterministic AudioBuffer noise
                    if (window.AudioBuffer && AudioBuffer.prototype.getChannelData) {
                        const origGetChannelData = AudioBuffer.prototype.getChannelData;
                        AudioBuffer.prototype.getChannelData = function() {
                            const buf = origGetChannelData.apply(this, arguments);
                            if (buf && buf.length > 0) {
                                const step = Math.max(1, Math.floor(buf.length / 64));
                                const eps = seed * 1e-7;
                                for (let i = 0; i < buf.length; i += step) {
                                    buf[i] = buf[i] + eps;
                                }
                            }
                            return buf;
                        };
                    }
                } catch(e) {}
            })();
            """.trimIndent()
    }
}
