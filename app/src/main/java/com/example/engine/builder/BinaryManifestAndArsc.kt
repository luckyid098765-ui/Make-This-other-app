package com.example.engine.builder

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin compiler for Android Binary XML (AXML) AndroidManifest.xml and resources.arsc.
 */
object BinaryManifestAndArsc {

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    // Standard android.R.attr resource IDs in exact order of our resource-mapped string pool prefix
    private val ATTR_RESOURCE_IDS = intArrayOf(
        0x01010001, // label
        0x01010003, // name
        0x01010010, // exported
        0x0101020c, // minSdkVersion
        0x0101021b, // versionCode
        0x0101021c, // versionName
        0x01010270, // targetSdkVersion
        0x010104ec  // usesCleartextTraffic
    )

    private const val IDX_ATTR_LABEL = 0
    private const val IDX_ATTR_NAME = 1
    private const val IDX_ATTR_EXPORTED = 2
    private const val IDX_ATTR_MIN_SDK = 3
    private const val IDX_ATTR_VERSION_CODE = 4
    private const val IDX_ATTR_VERSION_NAME = 5
    private const val IDX_ATTR_TARGET_SDK = 6
    private const val IDX_ATTR_CLEARTEXT = 7

    fun buildBinaryManifest(
        packageName: String,
        versionCode: Int,
        versionName: String,
        permissions: List<String>
    ): ByteArray {
        val strings = mutableListOf(
            "label",
            "name",
            "exported",
            "minSdkVersion",
            "versionCode",
            "versionName",
            "targetSdkVersion",
            "usesCleartextTraffic"
        )
        fun strIdx(s: String): Int {
            val existing = strings.indexOf(s)
            if (existing >= 0) return existing
            strings.add(s)
            return strings.lastIndex
        }

        val idxPrefix = strIdx("android")
        val idxNsUri = strIdx(ANDROID_NS)
        val idxPackageAttr = strIdx("package")
        val idxPackageVal = strIdx(packageName)
        val idxVersionNameVal = strIdx(versionName)
        val idxManifest = strIdx("manifest")
        val idxUsesSdk = strIdx("uses-sdk")
        val idxUsesPermission = strIdx("uses-permission")
        val idxApplication = strIdx("application")
        val idxActivity = strIdx("activity")
        val idxIntentFilter = strIdx("intent-filter")
        val idxAction = strIdx("action")
        val idxCategory = strIdx("category")
        val idxActivityName = strIdx("$packageName.MainActivity")
        val idxActionMain = strIdx("android.intent.action.MAIN")
        val idxCategoryLauncher = strIdx("android.intent.category.LAUNCHER")

        val permIndices = permissions.distinct().map { strIdx(it) }

        val body = ByteArrayOutputStream()
        // Start namespace
        body.write(startNamespace(idxPrefix, idxNsUri))

        // <manifest package="..." android:versionCode="..." android:versionName="...">
        body.write(
            startElement(
                nsIdx = -1,
                nameIdx = idxManifest,
                attrs = listOf(
                    XmlAttr(-1, idxPackageAttr, idxPackageVal, TYPE_STRING, idxPackageVal),
                    XmlAttr(idxNsUri, IDX_ATTR_VERSION_CODE, -1, TYPE_INT_DEC, versionCode),
                    XmlAttr(idxNsUri, IDX_ATTR_VERSION_NAME, idxVersionNameVal, TYPE_STRING, idxVersionNameVal)
                )
            )
        )

        // <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35" />
        body.write(
            startElement(
                nsIdx = -1,
                nameIdx = idxUsesSdk,
                attrs = listOf(
                    XmlAttr(idxNsUri, IDX_ATTR_MIN_SDK, -1, TYPE_INT_DEC, 24),
                    XmlAttr(idxNsUri, IDX_ATTR_TARGET_SDK, -1, TYPE_INT_DEC, 35)
                )
            )
        )
        body.write(endElement(-1, idxUsesSdk))

        // <uses-permission android:name="..." />
        for (pIdx in permIndices) {
            body.write(
                startElement(
                    nsIdx = -1,
                    nameIdx = idxUsesPermission,
                    attrs = listOf(
                        XmlAttr(idxNsUri, IDX_ATTR_NAME, pIdx, TYPE_STRING, pIdx)
                    )
                )
            )
            body.write(endElement(-1, idxUsesPermission))
        }

        // <application android:label="@string/app_name" android:usesCleartextTraffic="true">
        body.write(
            startElement(
                nsIdx = -1,
                nameIdx = idxApplication,
                attrs = listOf(
                    XmlAttr(idxNsUri, IDX_ATTR_LABEL, -1, TYPE_REFERENCE, 0x7f010000),
                    XmlAttr(idxNsUri, IDX_ATTR_CLEARTEXT, -1, TYPE_INT_BOOLEAN, -1)
                )
            )
        )

        // <activity android:name="pkg.MainActivity" android:exported="true">
        body.write(
            startElement(
                nsIdx = -1,
                nameIdx = idxActivity,
                attrs = listOf(
                    XmlAttr(idxNsUri, IDX_ATTR_NAME, idxActivityName, TYPE_STRING, idxActivityName),
                    XmlAttr(idxNsUri, IDX_ATTR_EXPORTED, -1, TYPE_INT_BOOLEAN, -1)
                )
            )
        )

        // <intent-filter>
        body.write(startElement(-1, idxIntentFilter, emptyList()))
        body.write(
            startElement(
                -1,
                idxAction,
                listOf(XmlAttr(idxNsUri, IDX_ATTR_NAME, idxActionMain, TYPE_STRING, idxActionMain))
            )
        )
        body.write(endElement(-1, idxAction))
        body.write(
            startElement(
                -1,
                idxCategory,
                listOf(XmlAttr(idxNsUri, IDX_ATTR_NAME, idxCategoryLauncher, TYPE_STRING, idxCategoryLauncher))
            )
        )
        body.write(endElement(-1, idxCategory))
        body.write(endElement(-1, idxIntentFilter))

        body.write(endElement(-1, idxActivity))
        body.write(endElement(-1, idxApplication))
        body.write(endElement(-1, idxManifest))
        body.write(endNamespace(idxPrefix, idxNsUri))

        val stringPoolChunk = buildStringPoolChunk(strings)
        val resourceMapChunk = buildResourceMapChunk(ATTR_RESOURCE_IDS)
        val bodyBytes = body.toByteArray()

        val totalSize = 8 + stringPoolChunk.size + resourceMapChunk.size + bodyBytes.size
        val out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        out.putShort(0x0003) // RES_XML_TYPE
        out.putShort(8)
        out.putInt(totalSize)
        out.put(stringPoolChunk)
        out.put(resourceMapChunk)
        out.put(bodyBytes)
        return out.array()
    }

    fun buildResourcesArsc(packageName: String, appName: String): ByteArray {
        val globalPool = buildStringPoolChunk(listOf(appName))
        val typeStringsPool = buildStringPoolChunk(listOf("string"))
        val keyStringsPool = buildStringPoolChunk(listOf("app_name"))

        // TypeSpec chunk (id=1, entryCount=1)
        val typeSpec = ByteBuffer.allocate(16 + 4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0202) // RES_TABLE_TYPE_SPEC_TYPE
            putShort(16)
            putInt(20)
            put(1.toByte()) // id
            put(0.toByte()) // res0
            putShort(0) // res1
            putInt(1) // entryCount
            putInt(0) // flags for entry 0
        }.array()

        // ResTable_config (56 bytes minimal standard size)
        val configSize = 56
        val typeHeaderSize = 20 + configSize // 76
        val entriesStart = typeHeaderSize + 4 // + 4 bytes for 1 entry offset
        val entryBytes = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
            // ResTable_entry (8 bytes)
            putShort(8) // size
            putShort(0) // flags
            putInt(0) // key index ("app_name")
            // Res_value (8 bytes)
            putShort(8) // size
            put(0.toByte()) // res0
            put(0x03.toByte()) // TYPE_STRING
            putInt(0) // global string pool index 0 (appName)
        }.array()
        val typeChunkSize = entriesStart + entryBytes.size
        val typeChunk = ByteBuffer.allocate(typeChunkSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0201) // RES_TABLE_TYPE_TYPE
            putShort(typeHeaderSize.toShort())
            putInt(typeChunkSize)
            put(1.toByte()) // id = 1 ("string")
            put(0.toByte()) // res0
            putShort(0) // res1
            putInt(1) // entryCount
            putInt(entriesStart)
            // config: first int is size
            putInt(configSize)
            put(ByteArray(configSize - 4))
            // offset table
            putInt(0)
            put(entryBytes)
        }.array()

        // Package chunk header is 288 bytes
        val pkgHeaderSize = 288
        val typeStringsOffset = pkgHeaderSize
        val keyStringsOffset = typeStringsOffset + typeStringsPool.size
        val pkgTotalSize = keyStringsOffset + keyStringsPool.size + typeSpec.size + typeChunk.size

        val pkgNameBytes = ByteArray(256)
        val pkgChars = packageName.take(127)
        for (i in pkgChars.indices) {
            val c = pkgChars[i].code
            pkgNameBytes[i * 2] = (c and 0xFF).toByte()
            pkgNameBytes[i * 2 + 1] = ((c ushr 8) and 0xFF).toByte()
        }

        val pkgChunk = ByteBuffer.allocate(pkgTotalSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0200) // RES_TABLE_PACKAGE_TYPE
            putShort(pkgHeaderSize.toShort())
            putInt(pkgTotalSize)
            putInt(0x7f) // package id
            put(pkgNameBytes)
            putInt(typeStringsOffset)
            putInt(1) // lastPublicType
            putInt(keyStringsOffset)
            putInt(1) // lastPublicKey
            putInt(0) // typeIdOffset
            put(typeStringsPool)
            put(keyStringsPool)
            put(typeSpec)
            put(typeChunk)
        }.array()

        val tableTotalSize = 12 + globalPool.size + pkgChunk.size
        return ByteBuffer.allocate(tableTotalSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0002) // RES_TABLE_TYPE
            putShort(12)
            putInt(tableTotalSize)
            putInt(1) // packageCount
            put(globalPool)
            put(pkgChunk)
        }.array()
    }

    private const val TYPE_REFERENCE = 0x01
    private const val TYPE_STRING = 0x03
    private const val TYPE_INT_DEC = 0x10
    private const val TYPE_INT_BOOLEAN = 0x12

    private data class XmlAttr(
        val nsIdx: Int,
        val nameIdx: Int,
        val rawValueIdx: Int,
        val dataType: Int,
        val data: Int
    )

    private fun buildStringPoolChunk(strings: List<String>): ByteArray {
        val offsets = IntArray(strings.size)
        val strData = ByteArrayOutputStream()
        for (i in strings.indices) {
            offsets[i] = strData.size()
            val s = strings[i]
            val len = s.length
            if (len < 0x8000) {
                strData.write(len and 0xFF)
                strData.write((len ushr 8) and 0xFF)
            } else {
                val high = ((len ushr 16) and 0x7FFF) or 0x8000
                val low = len and 0xFFFF
                strData.write(high and 0xFF); strData.write((high ushr 8) and 0xFF)
                strData.write(low and 0xFF); strData.write((low ushr 8) and 0xFF)
            }
            for (ch in s) {
                val code = ch.code
                strData.write(code and 0xFF)
                strData.write((code ushr 8) and 0xFF)
            }
            strData.write(0)
            strData.write(0)
        }
        while (strData.size() % 4 != 0) strData.write(0)

        val headerSize = 28
        val stringsStart = headerSize + strings.size * 4
        val chunkSize = stringsStart + strData.size()
        val buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0x0001) // RES_STRING_POOL_TYPE
        buf.putShort(headerSize.toShort())
        buf.putInt(chunkSize)
        buf.putInt(strings.size)
        buf.putInt(0) // styleCount
        buf.putInt(0) // flags = UTF-16LE
        buf.putInt(stringsStart)
        buf.putInt(0) // stylesStart
        offsets.forEach { buf.putInt(it) }
        buf.put(strData.toByteArray())
        return buf.array()
    }

    private fun buildResourceMapChunk(ids: IntArray): ByteArray {
        val size = 8 + ids.size * 4
        val buf = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0x0180) // RES_XML_RESOURCE_MAP_TYPE
        buf.putShort(8)
        buf.putInt(size)
        ids.forEach { buf.putInt(it) }
        return buf.array()
    }

    private fun startNamespace(prefixIdx: Int, uriIdx: Int): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0100)
            putShort(16)
            putInt(24)
            putInt(1) // lineNumber
            putInt(-1) // comment
            putInt(prefixIdx)
            putInt(uriIdx)
        }.array()

    private fun endNamespace(prefixIdx: Int, uriIdx: Int): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0101)
            putShort(16)
            putInt(24)
            putInt(1)
            putInt(-1)
            putInt(prefixIdx)
            putInt(uriIdx)
        }.array()

    private fun startElement(nsIdx: Int, nameIdx: Int, attrs: List<XmlAttr>): ByteArray {
        val chunkSize = 36 + attrs.size * 20
        return ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0102)
            putShort(16)
            putInt(chunkSize)
            putInt(1) // lineNumber
            putInt(-1) // comment
            putInt(nsIdx)
            putInt(nameIdx)
            putShort(20) // attributeStart
            putShort(20) // attributeSize
            putShort(attrs.size.toShort())
            putShort(0) // idIndex
            putShort(0) // classIndex
            putShort(0) // styleIndex
            for (a in attrs) {
                putInt(a.nsIdx)
                putInt(a.nameIdx)
                putInt(a.rawValueIdx)
                putShort(8) // TypedValue size
                put(0.toByte()) // res0
                put(a.dataType.toByte())
                putInt(a.data)
            }
        }.array()
    }

    private fun endElement(nsIdx: Int, nameIdx: Int): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0103)
            putShort(16)
            putInt(24)
            putInt(1)
            putInt(-1)
            putInt(nsIdx)
            putInt(nameIdx)
        }.array()
}
