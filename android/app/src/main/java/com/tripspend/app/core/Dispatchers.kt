package com.tripspend.app.core

import javax.inject.Qualifier

/** Dispatcher para red y base de datos (inyectado para poder sustituirlo en pruebas). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** Ámbito de corrutinas que vive lo mismo que la aplicación. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
