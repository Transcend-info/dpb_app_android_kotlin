package com.transcend.bcr.utils

import android.util.Log
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.lang.Exception
import java.lang.IllegalStateException
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.regex.Pattern

object RegexUtils {
    const val VERSION = "\\d{1,2}\\.\\d{1,2}(\\.\\d{1,2})?" // ##.##[.##]
    const val NUMERIC = "-?\\d+(\\.\\d+)?"
    const val HTML_TAG = "<(\\/?)(\\w+)[^>]*(\\/?)>+"
    const val HTML_BODY = "([-|\\w|\\.| ]+)"
    const val HTML_RAW = HTML_TAG + HTML_BODY + HTML_TAG
    const val HTML_FILE_NAME = "<b>[^<]+</b>"
    const val HTML_FILE_SIZE = "<td align=right>[^<]+B"
    fun stripHtmlTags(s: String?): List<String> {
        val list: MutableList<String> = ArrayList()
        if (isEmpty(s)) {
            return list
        }
        val pattern = Pattern.compile(HTML_RAW)
        val matcher = pattern.matcher(s)
        try {
            while (matcher.find()) {
                var group = matcher.group()
                group = group.replace(HTML_TAG.toRegex(), "")
                list.add(group)
            }
        } catch (e: IllegalStateException) {
            return list
        }
        return list
    }

    /** For DPB 20/52, using Novatek native http request to get files list
     * due to getting audio files list function is currently not supported by FW.
     */
    fun stripNativeHtmlTags(s: String?): List<String> {
        val list: MutableList<String> = ArrayList()
        if (isEmpty(s)) {
            return list
        }
        val pathPattern = Pattern.compile(HTML_FILE_NAME)
        val pathMatcher = pathPattern.matcher(s)
        val sizePattern = Pattern.compile(HTML_FILE_SIZE)
        val sizeMatcher = sizePattern.matcher(s)
        try {
            while (pathMatcher.find() && sizeMatcher.find()) {
                var pathGroup = pathMatcher.group()
                pathGroup = pathGroup.replace(HTML_TAG.toRegex(), "")
                list.add(pathGroup)
                var sizeGroup = sizeMatcher.group()
                sizeGroup = sizeGroup.replace(HTML_TAG.toRegex(), "")
                list.add(sizeGroup)
            }
        } catch (e: IllegalStateException) {
            if (pathMatcher.find()) {
                val pathGroup = pathMatcher.group()
            }
            list.clear()
        }
        return list
    }

    fun isVersion(s: String): Boolean {
        return if (isEmpty(s)) {
            false
        } else s.matches(Regex(VERSION))
    }

    fun isNumeric(s: String): Boolean {
        return if (isEmpty(s)) {
            false
        } else s.matches(Regex(NUMERIC))
    }

    fun isEmpty(s: String?): Boolean {
        return null == s || s.length == 0
    }

    fun isEmpty(s: CharSequence?): Boolean {
        return null == s || s.length == 0
    }

    fun isWithin(s: CharSequence, min: Int, max: Int): Boolean {
        return min <= s.length && s.length <= max
    }

    fun hasLine(s: String?): Boolean {
        return !isEmpty(s)
    }

    fun htmlParser(xmlStr: String): List<String> {
        val result: MutableList<String> = ArrayList()
        var factory: XmlPullParserFactory? = null
        try {
            factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            val stream: InputStream =
                ByteArrayInputStream(xmlStr.toByteArray(StandardCharsets.UTF_8))
            parser.setInput(stream, "utf-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_DOCUMENT -> {
                    }
                    XmlPullParser.START_TAG -> {
                        Log.i("parser", parser.name)
                        val tag = parser.name
                        if (tag == "Path") {
                            val path = parser.nextText().split("\\\\").toTypedArray()
                            result.add(path[path.size - 1])
                        } else if (tag == "Type") {
                            result.add(parser.nextText())
                        } else if (tag == "Size") {
                            result.add(parser.nextText())
                        } else if (tag == "Width") {
                            result.add(parser.nextText())
                        } else if (tag == "Height") {
                            result.add(parser.nextText())
                        } else if (tag == "Length") {
                            result.add(parser.nextText())
                        }
                    }
                    XmlPullParser.END_TAG -> {
                    }
                }
                event = parser.next()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }
}