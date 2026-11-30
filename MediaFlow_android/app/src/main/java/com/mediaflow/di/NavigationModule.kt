package com.mediaflow.di

import android.content.Context

interface NavigationModuleInterface {
    // Navigation-related bindings go here
}

class NavigationModuleImpl(
    private val context: Context
) : NavigationModuleInterface {

    companion object {
        fun create(context: Context): NavigationModuleInterface {
            return NavigationModuleImpl(context)
        }
    }
}