package it.lumina.app.ui

/** Italian labels for the progress panel, the inventory and the shared header. */
internal fun Int.quantity(singular: String, plural: String) =
    "$this ${if (this == 1) singular else plural}"

internal fun Int.crystalCount() = quantity("cristallo", "cristalli")
internal fun Int.fragmentCount() = quantity("frammento", "frammenti")
internal fun Int.completedOf(total: Int) = quantity("tappa completata", "tappe completate") + " su $total"
