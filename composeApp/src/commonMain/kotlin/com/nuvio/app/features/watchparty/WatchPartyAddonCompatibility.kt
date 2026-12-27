package com.nuvio.app.features.watchparty

import com.nuvio.app.features.addons.ManagedAddon

/** A credential-free description of the enabled addons that can affect stream resolution. */
fun watchPartyAddonSignature(addons: List<ManagedAddon>): List<PartyAddonSignature> = addons
    .asSequence()
    .filter { it.isActive }
    .mapNotNull { it.manifest }
    .filter { manifest -> manifest.resources.any { it.name.equals("stream", ignoreCase = true) } }
    .map { PartyAddonSignature(id = it.id, version = it.version) }
    .distinctBy { it.id to it.version }
    .sortedWith(compareBy(PartyAddonSignature::id, PartyAddonSignature::version))
    .toList()

data class PartyAddonMismatch(
    val missing: List<PartyAddonSignature>,
    val extra: List<PartyAddonSignature>,
) {
    val differs: Boolean get() = missing.isNotEmpty() || extra.isNotEmpty()
}

/**
 * Whether both have said which add-ons they have, and they are not the same.
 *
 * The list is sent from the lobby. A host who started the party from the player has not sent one, and an empty list
 * read as "no add-ons" told everybody they differed.
 */
fun knownPartyAddonDifference(host: List<PartyAddonSignature>, participant: List<PartyAddonSignature>): Boolean =
    host.isNotEmpty() && participant.isNotEmpty() && comparePartyAddonSignatures(host, participant).differs

fun comparePartyAddonSignatures(
    host: List<PartyAddonSignature>,
    participant: List<PartyAddonSignature>,
): PartyAddonMismatch {
    val hostSet = host.toSet()
    val participantSet = participant.toSet()
    return PartyAddonMismatch(
        missing = (hostSet - participantSet).sortedWith(compareBy(PartyAddonSignature::id, PartyAddonSignature::version)),
        extra = (participantSet - hostSet).sortedWith(compareBy(PartyAddonSignature::id, PartyAddonSignature::version)),
    )
}
