package studio.montage.app.script

import java.math.BigDecimal

/** Sec-MS-GEC token for the Edge read-aloud endpoint. Port of the edge-tts (rany2) drm module. */
object EdgeDrm {
    private const val M = 0xFFFFFFFFL
    private const val TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    private const val WIN_EPOCH = 11644473600L
    private val INITIAL = longArrayOf(0x6A09E667L, 0xBB67AE85L, 0x3C6EF372L, 0xA54FF53AL, 0x510E527FL, 0x9B05688CL, 0x1F83D9ABL, 0x5BE0CD19L)
    private val STATE = longArrayOf(0xFD9FBEA2L, 0x91243CE7L, 0xBE499094L, 0xCD2E1E0AL, 0x6C006F49L, 0x4BD35ABL, 0xFEB0A7E4L, 0x3EFFBD2L)
    private val SCHEDULE = longArrayOf(0xEB24BF9EL, 0x1558691FL, 0xA0C09EE2L, 0xCFA32BAL, 0xA622EE8CL, 0xD1DD9491L, 0xC0DD25A0L, 0xF9E70AB6L, 0xF0C31573L, 0x7058CE4EL, 0x7188E606L, 0xE5AB33L, 0xD258B060L, 0x72766564L)
    private val RC = longArrayOf(0x428A2F98L, 0x71374491L, 0xB5C0FBCFL, 0xE9B5DBA5L, 0x3956C25BL, 0x59F111F1L, 0x923F82A4L, 0xAB1C5ED5L, 0xD807AA98L, 0x12835B01L, 0x243185BEL, 0x550C7DC3L, 0x72BE5D74L, 0x80DEB1FEL, 0x9BDC06A7L, 0xC19BF174L, 0xE49B69C1L, 0xEFBE4786L, 0xFC19DC6L, 0x240CA1CCL, 0x2DE92C6FL, 0x4A7484AAL, 0x5CB0A9DCL, 0x76F988DAL, 0x983E5152L, 0xA831C66DL, 0xB00327C8L, 0xBF597FC7L, 0xC6E00BF3L, 0xD5A79147L, 0x6CA6351L, 0x14292967L, 0x27B70A85L, 0x2E1B2138L, 0x4D2C6DFCL, 0x53380D13L, 0x650A7354L, 0x766A0ABBL, 0x81C2C92EL, 0x92722C85L, 0xA2BFE8A1L, 0xA81A664BL, 0xC24B8B70L, 0xC76C51A3L, 0xD192E819L, 0xD6990624L, 0xF40E3585L, 0x106AA070L, 0x19A4C116L, 0x1E376C08L, 0x2748774CL, 0x34B0BCB5L, 0x391C0CB3L, 0x4ED8AA4AL, 0x5B9CCA4FL, 0x682E6FF3L, 0x748F82EEL, 0x78A5636FL, 0x84C87814L, 0x8CC70208L, 0x90BEFFFAL, 0xA4506CEBL, 0xBEF9A3F7L, 0xC67178F2L)
    private val CS_COEF = longArrayOf(0xE82E91B1L, 0x44DE24C6L, 0x3BEB65BCL, 0xC89C5933L, 0x8D1EC211L, 0x314EF5D5L, 0xE92491B1L, 0xF0A5B9D5L, 0x6064CF3L, 0xDA79FA60L, 0xBED20560L, 0x89F9C9F8L, 0x35FA38C6L, 0xCB49E3C6L)
    private val CS_OFF = longArrayOf(0xB32700D0L, 0x88DFF51DL, 0x29514038L, 0xB328CBDFL, 0xD405B4D5L, 0x26E55F3CL, 0x607801C6L, 0x82B2C1FBL, 0xFA51A3DAL, 0x207CC464L, 0x3C3C74F3L, 0xD2D14B61L, 0xBB04A2C1L, 0xC5626167L)
    private const val ADJ = 0xC9DC06A7L
    private const val SIG0_ADJ = 0x059C0B80L
    private const val SIG1_ADJ = 0x000B92C0L
    private const val CS_FACTOR = 0x82893933L
    private const val CS_ADJ0 = 0xF2F90B1AL
    private const val CS_ADJ1 = 0x0B1A0000L

    private fun ror(x: Long, n: Int): Long { val v = x and M; return ((v ushr n) or (v shl (32 - n))) and M }
    private fun rol16(x: Long) = ror(x, 16)
    private fun s0(x: Long) = (ror(x, 7) xor ror(x, 18) xor ((x and M) ushr 3)) and M
    private fun s1(x: Long) = (ror(x, 17) xor ror(x, 19) xor ((x and M) ushr 10)) and M

    private fun rounds(state: LongArray, w: LongArray, first: Int): LongArray {
        val k = if (first == 14) RC.copyOf().also { it[14] = ADJ } else RC
        var a = state[0]; var b = state[1]; var c = state[2]; var d = state[3]
        var e = state[4]; var f = state[5]; var g = state[6]; var h = state[7]
        for (i in first until 64) {
            val t1 = (h + (ror(e, 6) xor ror(e, 11) xor ror(e, 25)) + (g xor (e and (f xor g))) + k[i] + w[i]) and M
            val t2 = ((ror(a, 2) xor ror(a, 13) xor ror(a, 22)) + ((a and b) or (c and (a or b)))) and M
            h = g; g = f; f = e; e = (d + t1) and M; d = c; c = b; b = a; a = (t1 + t2) and M
        }
        return longArrayOf(a, b, c, d, e, f, g, h)
    }

    private fun expand(w: MutableList<Long>, from: Int) {
        for (i in from until 64) w.add((s1(w[i - 2]) + w[i - 7] + s0(w[i - 15]) + w[i - 16]) and M)
    }

    private fun be(data: ByteArray, off: Int, n: Int): Long { var v = 0L; for (i in 0 until n) v = (v shl 8) or (data[off + i].toLong() and 0xFF); return v }

    private fun shaInit(d7: ByteArray): LongArray {
        val w = MutableList(14) { 0L }
        w.add(be(d7, 0, 3)); w.add(be(d7, 3, 4))
        for (i in 16 until 30) {
            var v = SCHEDULE[i - 16]
            if (i - 2 >= 14) v += if (i == 16) (s1(w[i - 2]) xor SIG1_ADJ) else s1(w[i - 2])
            if (i - 7 >= 14) v += w[i - 7]
            if (i - 15 >= 14) v += if (i == 29) (s0(w[i - 15]) xor SIG0_ADJ) else s0(w[i - 15])
            w.add(v and M)
        }
        w.add((s1(w[28]) + w[23] + s0(w[15]) + w[14] + ADJ - RC[14]) and M)
        expand(w, 31)
        val working = rounds(STATE, w.toLongArray(), 14)
        return LongArray(8) { (INITIAL[it] + working[it]) and M }
    }

    private fun shaDigest(data: ByteArray): ByteArray {
        val length = 57 + data.size
        val tail = data.copyOfRange(7, data.size)
        val padLen = Math.floorMod(55 - length, 64)
        val bos = java.io.ByteArrayOutputStream()
        bos.write(tail); bos.write(0x80); bos.write(ByteArray(padLen))
        val bits = length.toLong() * 8
        for (i in 7 downTo 0) bos.write(((bits ushr (8 * i)) and 0xFF).toInt())
        val padded = bos.toByteArray()
        var state = shaInit(data.copyOfRange(0, 7))
        var off = 0
        while (off < padded.size) {
            val w = MutableList(16) { be(padded, off + it * 4, 4) }
            expand(w, 16)
            val working = rounds(state, w.toLongArray(), 0)
            state = LongArray(8) { (state[it] + working[it]) and M }
            off += 64
        }
        val out = ByteArray(32)
        for (i in 0 until 8) for (j in 0 until 4) out[i * 4 + j] = ((state[i] ushr (24 - 8 * j)) and 0xFF).toByte()
        return out
    }

    private fun le(b: ByteArray, off: Int): Long = (b[off].toLong() and 0xFF) or ((b[off + 1].toLong() and 0xFF) shl 8) or
        ((b[off + 2].toLong() and 0xFF) shl 16) or ((b[off + 3].toLong() and 0xFF) shl 24)

    private fun cs64(data: ByteArray, digest: ByteArray): LongArray {
        val keyA = le(digest, 0) or 1L
        val keyB = le(digest, 4) or 1L
        val factors = longArrayOf((keyA * CS_FACTOR) and M, (keyB * CS_FACTOR) and M)
        val terms = ArrayList<Long>(); val offsets = ArrayList<Long>()
        for (i in CS_COEF.indices) { terms.add((CS_COEF[i] * factors[i % 2]) and M); offsets.add(CS_OFF[i]) }
        val buf = byteArrayOf(0) + data
        val padded = buf.copyOf(buf.size + Math.floorMod(-buf.size, 4))
        val words = ArrayList<Long>()
        for (i in 0 until padded.size / 4) words.add(le(padded, i * 4))
        if (words.size % 2 == 1) words.add(0L)
        for ((idx, word) in words.withIndex()) {
            var term = word * (if (idx % 2 == 0) keyA else keyB)
            var offset = rol16(word) * (if (idx % 2 == 0) 0xEF0569FBL else 0xC31713DBL)
            if (idx == 0) { term += CS_ADJ0 * factors[0]; offset += CS_ADJ1 }
            terms.add(term and M); offsets.add(offset and M)
        }
        var swapAcc = 0L; var swapLast = 0L; var state = 0L; var acc = 0L
        var i = 0
        while (i < terms.size) {
            val x = terms[i]; val y = terms[i + 1]
            var t = rol16((offsets[i] + x) and M)
            var q = (t * 0x76F50F34L) and M
            swapAcc = (swapAcc + ((rol16(q) * 0xC3EFEA97L + q) and M)) and M
            t = rol16((offsets[i + 1] + y) and M)
            q = (t * 0x1881CE3CL) and M
            swapLast = (rol16(q) * 0x35BD1EC9L + q) and M
            swapAcc = (swapAcc + swapLast) and M

            state = (state * keyA + x) and M
            state = (rol16(state) * 0xCF98B111L) and M
            state = (rol16(state) * 0x87085B9FL) and M
            state = (rol16(state) * 0x12CEB96DL) and M
            state = (rol16(state) * 0x257E1D83L) and M
            acc = (acc + state) and M
            t = (state * keyB + y) and M
            t = (rol16(t) * 0xA27416F5L) and M
            t = (rol16(t) * 0xD38396FFL) and M
            state = (rol16((rol16(t) * 0x7C932B89L) and M) * 0xBFA49F69L) and M
            acc = (acc + state) and M
            i += 2
        }
        return longArrayOf((swapLast xor state) and M, (swapAcc xor acc) and M)
    }

    private fun hexLe(v: Long): String { val sb = StringBuilder(); for (i in 0 until 4) sb.append("%02X".format((v ushr (8 * i)) and 0xFF)); return sb.toString() }

    fun gec(unixSeconds: Double): String {
        var ticks = unixSeconds + WIN_EPOCH
        ticks -= ticks % 300
        ticks *= 1e9 / 100
        val str = BigDecimal(ticks).toBigInteger().toString() + TOKEN
        val data = str.toByteArray(Charsets.US_ASCII)
        val digest = shaDigest(data)
        val c = cs64(data, digest)
        return hexLe(c[0]) + hexLe(c[1]) + "-" + digest.joinToString("") { "%02X".format(it) }
    }
}
