package com.transcend.bcr.utils

import java.util.*

object EventBundleUtils {
    private const val EVENT_COMMAND = 3020
    private const val EVENT_LENGTH = 3

    /**
     * <Command>3020</Command>
     * <Status>CODE</Status>
     * <Value>VALUE</Value>
     */
    private val bundles: MutableList<EventBundle> = ArrayList()
    operator fun get(list: List<String>): List<EventBundle> {
        bundles.clear()
        return getEventBundles(list, numEvents(list))
    }

    private fun getEventBundles(list: List<String>, count: Int): List<EventBundle> {
        for (index in 0 until count) {
            if (invalidCommand(list, index)) {
                continue
            }
            val bundle = getEventBundle(list, index)
            bundles.add(bundle)
        }
        return bundles
    }

    private fun getEventBundle(list: List<String>, index: Int): EventBundle {
        val code = EventBundleUtils[list, index * EVENT_LENGTH + 1]
        val value = EventBundleUtils[list, index * EVENT_LENGTH + 2]
        return EventBundle(code, value)
    }

    private fun invalidCommand(list: List<String>, index: Int): Boolean {
        val command = EventBundleUtils[list, index * EVENT_LENGTH]
        return command != EVENT_COMMAND
    }

    private fun numEvents(list: List<String>): Int {
        return list.size / EVENT_LENGTH
    }

    private operator fun get(list: List<String>, index: Int): Int {
        val payload = list[index]
        return if (RegexUtils.isNumeric(payload)) {
            Integer.valueOf(payload)
        } else -1
    }
}