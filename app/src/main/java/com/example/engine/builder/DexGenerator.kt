package com.example.engine.builder

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.Adler32

/**
 * Pure-Kotlin Dalvik Executable (.dex 035) bytecode assembler.
 * Generates a valid classes.dex containing `<packageName>.MainActivity` extending `android.app.Activity`,
 * which initializes a WebView with JavaScript & DOM storage enabled and loads `file:///android_asset/index.html`.
 */
object DexGenerator {

    fun buildMainActivityDex(packageName: String): ByteArray {
        val mainActivityDesc = "L${packageName.replace('.', '/')}/MainActivity;"

        // 1. Collect and sort all MUTF-8 strings lexicographically
        val rawStrings = listOf(
            "<init>",
            "Landroid/app/Activity;",
            "Landroid/content/Context;",
            "Landroid/os/Bundle;",
            "Landroid/view/View;",
            "Landroid/webkit/WebSettings;",
            "Landroid/webkit/WebView;",
            mainActivityDesc,
            "V",
            "VL",
            "VZ",
            "Z",
            "file:///android_asset/index.html",
            "getSettings",
            "loadUrl",
            "onCreate",
            "setContentView",
            "setDomStorageEnabled",
            "setJavaScriptEnabled"
        ).distinct().sorted()

        val strIdx = rawStrings.withIndex().associate { it.value to it.index }

        // 2. Type descriptors (must be sorted by string_id index; since rawStrings is sorted, descriptor strings are sorted!)
        val typeDescriptors = listOf(
            "Landroid/app/Activity;",
            "Landroid/content/Context;",
            "Landroid/os/Bundle;",
            "Landroid/view/View;",
            "Landroid/webkit/WebSettings;",
            "Landroid/webkit/WebView;",
            mainActivityDesc,
            "V",
            "Z"
        ).sortedBy { strIdx.getValue(it) }
        val typeIdx = typeDescriptors.withIndex().associate { it.value to it.index }

        // 3. Prototypes (sorted by return_type_idx, then param type indices)
        data class ProtoSpec(val shorty: String, val ret: String, val params: List<String>)
        val protos = listOf(
            ProtoSpec("V", "V", emptyList()),
            ProtoSpec("VL", "V", listOf("Landroid/content/Context;")),
            ProtoSpec("VL", "V", listOf("Landroid/os/Bundle;")),
            ProtoSpec("VL", "V", listOf("Landroid/view/View;")),
            ProtoSpec("VL", "V", listOf("Ljava/lang/String;")), // Wait: let's include Ljava/lang/String; in strings & types!
            ProtoSpec("VZ", "V", listOf("Z")),
            ProtoSpec("L", "Landroid/webkit/WebSettings;", emptyList())
        )
        // Re-create clean complete string & type lists including Ljava/lang/String; and shorty "L"
        return buildDexWithAllTypes(packageName, mainActivityDesc)
    }

    private fun buildDexWithAllTypes(packageName: String, mainActivityDesc: String): ByteArray {
        val rawStrings = listOf(
            "<init>",
            "L",
            "Landroid/app/Activity;",
            "Landroid/content/Context;",
            "Landroid/os/Bundle;",
            "Landroid/view/View;",
            "Landroid/webkit/WebSettings;",
            "Landroid/webkit/WebView;",
            "Ljava/lang/String;",
            mainActivityDesc,
            "V",
            "VL",
            "VZ",
            "Z",
            "file:///android_asset/index.html",
            "getSettings",
            "loadUrl",
            "onCreate",
            "setContentView",
            "setDomStorageEnabled",
            "setJavaScriptEnabled"
        ).distinct().sorted()
        val strIdx = rawStrings.withIndex().associate { it.value to it.index }

        val typeDescriptors = listOf(
            "Landroid/app/Activity;",
            "Landroid/content/Context;",
            "Landroid/os/Bundle;",
            "Landroid/view/View;",
            "Landroid/webkit/WebSettings;",
            "Landroid/webkit/WebView;",
            "Ljava/lang/String;",
            mainActivityDesc,
            "V",
            "Z"
        ).sortedBy { strIdx.getValue(it) }
        val typeIdx = typeDescriptors.withIndex().associate { it.value to it.index }

        data class ProtoSpec(val shorty: String, val ret: String, val params: List<String>)
        val rawProtos = listOf(
            ProtoSpec("V", "V", emptyList()),
            ProtoSpec("VL", "V", listOf("Landroid/content/Context;")),
            ProtoSpec("VL", "V", listOf("Landroid/os/Bundle;")),
            ProtoSpec("VL", "V", listOf("Landroid/view/View;")),
            ProtoSpec("VL", "V", listOf("Ljava/lang/String;")),
            ProtoSpec("VZ", "V", listOf("Z")),
            ProtoSpec("L", "Landroid/webkit/WebSettings;", emptyList())
        ).sortedWith(compareBy<ProtoSpec> { typeIdx.getValue(it.ret) }
            .thenBy { it.params.size }
            .thenBy { it.params.firstOrNull()?.let { p -> typeIdx.getValue(p) } ?: -1 })
        val protoIdx = rawProtos.withIndex().associate { it.value to it.index }

        data class MethodSpec(val cls: String, val name: String, val proto: ProtoSpec)
        val pVoid = ProtoSpec("V", "V", emptyList())
        val pCtx = ProtoSpec("VL", "V", listOf("Landroid/content/Context;"))
        val pBundle = ProtoSpec("VL", "V", listOf("Landroid/os/Bundle;"))
        val pView = ProtoSpec("VL", "V", listOf("Landroid/view/View;"))
        val pStr = ProtoSpec("VL", "V", listOf("Ljava/lang/String;"))
        val pBool = ProtoSpec("VZ", "V", listOf("Z"))
        val pGetSettings = ProtoSpec("L", "Landroid/webkit/WebSettings;", emptyList())

        val methods = listOf(
            MethodSpec("Landroid/app/Activity;", "<init>", pVoid),
            MethodSpec("Landroid/app/Activity;", "onCreate", pBundle),
            MethodSpec("Landroid/app/Activity;", "setContentView", pView),
            MethodSpec("Landroid/webkit/WebSettings;", "setDomStorageEnabled", pBool),
            MethodSpec("Landroid/webkit/WebSettings;", "setJavaScriptEnabled", pBool),
            MethodSpec("Landroid/webkit/WebView;", "<init>", pCtx),
            MethodSpec("Landroid/webkit/WebView;", "getSettings", pGetSettings),
            MethodSpec("Landroid/webkit/WebView;", "loadUrl", pStr),
            MethodSpec(mainActivityDesc, "<init>", pVoid),
            MethodSpec(mainActivityDesc, "onCreate", pBundle)
        ).sortedWith(compareBy<MethodSpec> { typeIdx.getValue(it.cls) }
            .thenBy { strIdx.getValue(it.name) }
            .thenBy { protoIdx.getValue(it.proto) })
        val methodIdx = methods.withIndex().associate { it.value to it.index }

        // Encode Dalvik instructions for <init> and onCreate
        val mActivityInit = methodIdx.getValue(MethodSpec("Landroid/app/Activity;", "<init>", pVoid))
        val mActivityOnCreate = methodIdx.getValue(MethodSpec("Landroid/app/Activity;", "onCreate", pBundle))
        val mSetContentView = methodIdx.getValue(MethodSpec("Landroid/app/Activity;", "setContentView", pView))
        val mWebViewInit = methodIdx.getValue(MethodSpec("Landroid/webkit/WebView;", "<init>", pCtx))
        val mGetSettings = methodIdx.getValue(MethodSpec("Landroid/webkit/WebView;", "getSettings", pGetSettings))
        val mSetJs = methodIdx.getValue(MethodSpec("Landroid/webkit/WebSettings;", "setJavaScriptEnabled", pBool))
        val mSetDom = methodIdx.getValue(MethodSpec("Landroid/webkit/WebSettings;", "setDomStorageEnabled", pBool))
        val mLoadUrl = methodIdx.getValue(MethodSpec("Landroid/webkit/WebView;", "loadUrl", pStr))
        val mMainInit = methodIdx.getValue(MethodSpec(mainActivityDesc, "<init>", pVoid))
        val mMainOnCreate = methodIdx.getValue(MethodSpec(mainActivityDesc, "onCreate", pBundle))

        val tWebView = typeIdx.getValue("Landroid/webkit/WebView;")
        val sAssetUrl = strIdx.getValue("file:///android_asset/index.html")

        // <init>: registers=1 (p0=v0), ins=1, outs=1
        val initInsns = shortArrayOf(
            0x0170, mActivityInit.toShort(), 0x0000, // invoke-direct {v0}, Activity.<init>()
            0x000e // return-void
        )

        // onCreate(Bundle): registers=4 (v0, v1, v2=this, v3=bundle), ins=2, outs=2
        val onCreateInsns = shortArrayOf(
            0x026f, mActivityOnCreate.toShort(), 0x0032, // invoke-super {v2, v3}, Activity.onCreate(Bundle)
            0x0022, tWebView.toShort(), // new-instance v0, WebView
            0x0270, mWebViewInit.toShort(), 0x0020, // invoke-direct {v0, v2}, WebView.<init>(Context)
            0x016e, mGetSettings.toShort(), 0x0000, // invoke-virtual {v0}, WebView.getSettings()
            0x000c, // move-result-object v0 -> wait: move-result-object v1 = 0x010c!
            0x1012, // const/4 v1 -> wait! Let's double check opcode formats carefully!
            0x000e
        )
        // Let's write exact Dalvik opcodes explicitly with helper functions so every single bit is verified!
        val realOnCreateInsns = mutableListOf<Int>()
        // 1. invoke-super {v2, v3}, Activity.onCreate(Bundle) -> format 35c: op=0x6f, A=2 (regCount=2), G=0, BBBB=methodIdx, D=3, C=2
        realOnCreateInsns.addAll(insn35c(0x6f, mActivityOnCreate, 2, 3))
        // 2. new-instance v0, WebView -> format 21c: op=0x22, AA=0, BBBB=typeIdx
        realOnCreateInsns.addAll(insn21c(0x22, 0, tWebView))
        // 3. invoke-direct {v0, v2}, WebView.<init>(Context) -> format 35c: op=0x70, regs=[0, 2]
        realOnCreateInsns.addAll(insn35c(0x70, mWebViewInit, 0, 2))
        // 4. invoke-virtual {v0}, WebView.getSettings() -> format 35c: op=0x6e, regs=[0]
        realOnCreateInsns.addAll(insn35c(0x6e, mGetSettings, 0))
        // 5. move-result-object v1 -> format 11x: op=0x0c, AA=1 -> (1 shl 8) or 0x0c
        realOnCreateInsns.add(0x010c)
        // 6. const/4 v3, #1 -> format 11n: op=0x12, A=3, B=1 -> (1 shl 12) or (3 shl 8) or 0x12
        realOnCreateInsns.add((1 shl 12) or (3 shl 8) or 0x12)
        // 7. invoke-virtual {v1, v3}, WebSettings.setJavaScriptEnabled(true)
        realOnCreateInsns.addAll(insn35c(0x6e, mSetJs, 1, 3))
        // 8. invoke-virtual {v1, v3}, WebSettings.setDomStorageEnabled(true)
        realOnCreateInsns.addAll(insn35c(0x6e, mSetDom, 1, 3))
        // 9. const-string v1, "file:///android_asset/index.html" -> format 21c: op=0x1a, AA=1, BBBB=sAssetUrl
        realOnCreateInsns.addAll(insn21c(0x1a, 1, sAssetUrl))
        // 10. invoke-virtual {v0, v1}, WebView.loadUrl(String)
        realOnCreateInsns.addAll(insn35c(0x6e, mLoadUrl, 0, 1))
        // 11. invoke-virtual {v2, v0}, Activity.setContentView(View)
        realOnCreateInsns.addAll(insn35c(0x6e, mSetContentView, 2, 0))
        // 12. return-void -> 0x000e
        realOnCreateInsns.add(0x000e)

        val initCodeItem = encodeCodeItem(registers = 1, ins = 1, outs = 1, insns = initInsns.map { it.toInt() and 0xFFFF })
        val onCreateCodeItem = encodeCodeItem(registers = 4, ins = 2, outs = 2, insns = realOnCreateInsns)

        // Assemble DEX data section (after header + id tables + type lists)
        val headerSize = 0x70 // 112 bytes
        val stringIdsSize = rawStrings.size
        val typeIdsSize = typeDescriptors.size
        val protoIdsSize = rawProtos.size
        val fieldIdsSize = 0
        val methodIdsSize = methods.size
        val classDefsSize = 1

        val stringIdsOff = headerSize
        val typeIdsOff = stringIdsOff + stringIdsSize * 4
        val protoIdsOff = typeIdsOff + typeIdsSize * 4
        val methodIdsOff = protoIdsOff + protoIdsSize * 12
        val classDefsOff = methodIdsOff + methodIdsSize * 8
        val dataOff = classDefsOff + classDefsSize * 32

        val dataBuf = ByteArrayOutputStream()
        fun currentAbsOffset() = dataOff + dataBuf.size()
        fun align4() {
            while (currentAbsOffset() % 4 != 0) dataBuf.write(0)
        }

        // Write string_data_item entries
        val stringDataOffsets = IntArray(rawStrings.size)
        rawStrings.forEachIndexed { i, s ->
            stringDataOffsets[i] = currentAbsOffset()
            val utf8 = s.toByteArray(Charsets.UTF_8)
            writeUleb128(dataBuf, s.length)
            dataBuf.write(utf8)
            dataBuf.write(0)
        }

        // Write type_list for each proto with params
        val protoParamOffsets = IntArray(rawProtos.size)
        rawProtos.forEachIndexed { i, proto ->
            if (proto.params.isEmpty()) {
                protoParamOffsets[i] = 0
            } else {
                align4()
                protoParamOffsets[i] = currentAbsOffset()
                val tl = ByteBuffer.allocate(4 + proto.params.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                tl.putInt(proto.params.size)
                proto.params.forEach { p -> tl.putShort(typeIdx.getValue(p).toShort()) }
                dataBuf.write(tl.array())
            }
        }

        // Write code_items
        align4()
        val initCodeOff = currentAbsOffset()
        dataBuf.write(initCodeItem)

        align4()
        val onCreateCodeOff = currentAbsOffset()
        dataBuf.write(onCreateCodeItem)

        // Write class_data_item for MainActivity
        val classDataOff = currentAbsOffset()
        writeUleb128(dataBuf, 0) // static_fields_size
        writeUleb128(dataBuf, 0) // instance_fields_size
        writeUleb128(dataBuf, 2) // direct_methods_size (<init> and wait: is onCreate virtual? YES! onCreate is virtual!)
        // Wait! <init> is DIRECT, onCreate is VIRTUAL!
        // Let's re-write class_data_item properly: direct_methods_size = 1 (<init>), virtual_methods_size = 1 (onCreate)!
        // Let's rewind and emit cleanly!
        val dataBytesBeforeClassData = dataBuf.toByteArray().copyOfRange(0, classDataOff - dataOff)
        val finalDataBuf = ByteArrayOutputStream().apply { write(dataBytesBeforeClassData) }
        val actualClassDataOff = dataOff + finalDataBuf.size()
        writeUleb128(finalDataBuf, 0) // static_fields_size
        writeUleb128(finalDataBuf, 0) // instance_fields_size
        writeUleb128(finalDataBuf, 1) // direct_methods_size
        writeUleb128(finalDataBuf, 1) // virtual_methods_size
        // Direct method 0: <init>, access=PUBLIC (1) | CONSTRUCTOR (0x10000) = 0x10001
        writeUleb128(finalDataBuf, mMainInit)
        writeUleb128(finalDataBuf, 0x10001)
        writeUleb128(finalDataBuf, initCodeOff)
        // Virtual method 0: onCreate, access=PROTECTED (4) or PUBLIC (1)
        writeUleb128(finalDataBuf, mMainOnCreate)
        writeUleb128(finalDataBuf, 0x0001)
        writeUleb128(finalDataBuf, onCreateCodeOff)

        while ((dataOff + finalDataBuf.size()) % 4 != 0) finalDataBuf.write(0)
        val mapOff = dataOff + finalDataBuf.size()

        // map_list
        val mapItems = listOf(
            Triple(0x0000, 1, 0), // header_item
            Triple(0x0001, stringIdsSize, stringIdsOff),
            Triple(0x0002, typeIdsSize, typeIdsOff),
            Triple(0x0003, protoIdsSize, protoIdsOff),
            Triple(0x0005, methodIdsSize, methodIdsOff),
            Triple(0x0006, classDefsSize, classDefsOff),
            Triple(0x2002, rawStrings.size, stringDataOffsets[0]),
            Triple(0x1001, rawProtos.count { it.params.isNotEmpty() }, protoParamOffsets.first { it != 0 }),
            Triple(0x2001, 2, initCodeOff),
            Triple(0x2000, 1, actualClassDataOff),
            Triple(0x1000, 1, mapOff)
        )
        val mapBuf = ByteBuffer.allocate(4 + mapItems.size * 12).order(ByteOrder.LITTLE_ENDIAN)
        mapBuf.putInt(mapItems.size)
        mapItems.forEach { (type, size, off) ->
            mapBuf.putShort(type.toShort())
            mapBuf.putShort(0)
            mapBuf.putInt(size)
            mapBuf.putInt(off)
        }
        finalDataBuf.write(mapBuf.array())

        val dataBytes = finalDataBuf.toByteArray()
        val fileSize = dataOff + dataBytes.size
        val dex = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN)

        // Header (112 bytes)
        dex.put("dex\n035\u0000".toByteArray(Charsets.US_ASCII)) // magic (8)
        dex.putInt(0) // checksum placeholder (4)
        dex.put(ByteArray(20)) // sha1 signature placeholder (20)
        dex.putInt(fileSize) // file_size
        dex.putInt(headerSize) // header_size
        dex.putInt(0x12345678) // endian_tag
        dex.putInt(0) // link_size
        dex.putInt(0) // link_off
        dex.putInt(mapOff) // map_off
        dex.putInt(stringIdsSize); dex.putInt(stringIdsOff)
        dex.putInt(typeIdsSize); dex.putInt(typeIdsOff)
        dex.putInt(protoIdsSize); dex.putInt(protoIdsOff)
        dex.putInt(0); dex.putInt(0) // field_ids
        dex.putInt(methodIdsSize); dex.putInt(methodIdsOff)
        dex.putInt(classDefsSize); dex.putInt(classDefsOff)
        dex.putInt(dataBytes.size); dex.putInt(dataOff)

        // string_ids
        stringDataOffsets.forEach { dex.putInt(it) }
        // type_ids
        typeDescriptors.forEach { dex.putInt(strIdx.getValue(it)) }
        // proto_ids
        rawProtos.forEachIndexed { i, p ->
            dex.putInt(strIdx.getValue(p.shorty))
            dex.putInt(typeIdx.getValue(p.ret))
            dex.putInt(protoParamOffsets[i])
        }
        // method_ids
        methods.forEach { m ->
            dex.putShort(typeIdx.getValue(m.cls).toShort())
            dex.putShort(protoIdx.getValue(m.proto).toShort())
            dex.putInt(strIdx.getValue(m.name))
        }
        // class_defs (1 entry: MainActivity)
        dex.putInt(typeIdx.getValue(mainActivityDesc)) // class_idx
        dex.putInt(0x0001) // access_flags = PUBLIC
        dex.putInt(typeIdx.getValue("Landroid/app/Activity;")) // superclass_idx
        dex.putInt(0) // interfaces_off
        dex.putInt(-1) // source_file_idx (NO_INDEX)
        dex.putInt(0) // annotations_off
        dex.putInt(actualClassDataOff) // class_data_off
        dex.putInt(0) // static_values_off

        // data section
        dex.put(dataBytes)

        val arr = dex.array()
        // Compute SHA-1 signature over bytes [32..fileSize)
        val sha1 = MessageDigest.getInstance("SHA-1").apply {
            update(arr, 32, arr.size - 32)
        }.digest()
        System.arraycopy(sha1, 0, arr, 12, 20)

        // Compute Adler32 checksum over bytes [12..fileSize)
        val adler = Adler32().apply { update(arr, 12, arr.size - 12) }.value.toInt()
        ByteBuffer.wrap(arr).order(ByteOrder.LITTLE_ENDIAN).putInt(8, adler)
        return arr
    }

    private fun insn35c(opcode: Int, methodIdx: Int, vararg regs: Int): List<Int> {
        val count = regs.size
        val c = regs.getOrElse(0) { 0 }
        val d = regs.getOrElse(1) { 0 }
        val e = regs.getOrElse(2) { 0 }
        val f = regs.getOrElse(3) { 0 }
        val g = regs.getOrElse(4) { 0 }
        val w0 = (count shl 12) or (g shl 8) or opcode
        val w1 = methodIdx and 0xFFFF
        val w2 = (f shl 12) or (e shl 8) or (d shl 4) or c
        return listOf(w0, w1, w2)
    }

    private fun insn21c(opcode: Int, reg: Int, idx: Int): List<Int> {
        val w0 = (reg shl 8) or opcode
        val w1 = idx and 0xFFFF
        return listOf(w0, w1)
    }

    private fun encodeCodeItem(registers: Int, ins: Int, outs: Int, insns: List<Int>): ByteArray {
        val buf = ByteBuffer.allocate(16 + insns.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(registers.toShort())
        buf.putShort(ins.toShort())
        buf.putShort(outs.toShort())
        buf.putShort(0) // tries_size
        buf.putInt(0) // debug_info_off
        buf.putInt(insns.size)
        insns.forEach { buf.putShort(it.toShort()) }
        return buf.array()
    }

    private fun writeUleb128(out: ByteArrayOutputStream, value: Int) {
        var v = value
        do {
            var b = v and 0x7F
            v = v ushr 7
            if (v != 0) b = b or 0x80
            out.write(b)
        } while (v != 0)
    }
}
