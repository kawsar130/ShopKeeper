package com.shopkeeper.data.repository

/*
 * Failures the UI shows to the user. The repository returns these instead of exceptions with
 * English text, so view models can turn them into translated messages (see UiText). The
 * messages here are for logs only.
 */

/** Another active product of this shop already uses [code]. */
class ProductCodeTakenException(val code: String) :
    IllegalArgumentException("Product code '$code' is already used")

/** Shop settings are stored in the shop document, which only its owner may change. */
class NotShopOwnerException : IllegalStateException("Only the shop owner can change this")

/** The change must reach the cloud right away (or it would be reverted), but the device is offline. */
class OfflineException : IllegalStateException("Device is offline")

/** Staff management works on cloud shops only; Demo Mode is local to this device. */
class DemoModeException : IllegalStateException("Not available in Demo Mode")

/** There are no products to export. */
class NothingToExportException : IllegalStateException("No products to export")
