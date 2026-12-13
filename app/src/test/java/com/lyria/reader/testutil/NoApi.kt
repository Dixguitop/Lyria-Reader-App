package com.lyria.reader.testutil

import com.lyria.reader.core.network.LyriaApi
import java.lang.reflect.Proxy

/** LyriaApi que lanza si se llama: los tests de mapeo no deben tocar la red. */
fun noApi(): LyriaApi = Proxy.newProxyInstance(LyriaApi::class.java.classLoader, arrayOf(LyriaApi::class.java)) { _, m, _ ->
    throw AssertionError("No se esperaba llamar a ${m.name}")
} as LyriaApi
