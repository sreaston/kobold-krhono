package dev.koboldkrhono.ui

import dev.koboldkrhono.core.looksWrong
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.Settings
import dev.koboldkrhono.data.Shot
import kotlin.math.abs

/** True when Grub would like to eat [shot]: it is counted, and far from all the rest. */
fun Session.smellsWrong(shot: Shot): Boolean =
    !shot.excluded && looksWrong(shot.velocityMps, counted.filter { it.number != shot.number }.map { it.velocityMps })

/** What the crew says about the latest shot. The voices are silly but the facts are true. */
fun gossip(session: Session, settings: Settings): String {
    val shot = session.shots.last()
    if (shot.excluded) return "Grub: \"Shot ${shot.number} was crunchy.\""
    val before = session.counted.filter { it.number != shot.number }.map { it.velocityMps }
    if (before.isEmpty()) return "Skrit: \"First shot! Skrit wrote it on the wall.\""
    if (session.smellsWrong(shot)) return "Grub: \"Shot ${shot.number} smells wrong. Can Grub eat it?\""
    if (shot.velocityMps > before.max()) return "Skrit: \"New fastest! Skrit felt the wind.\""
    if (shot.velocityMps < before.min()) return "Mugg: \"New slowest. Mugg has seen moss go faster.\""
    val off = settings.velocity(shot.velocityMps - before.average())
    val by = abs(off).fixed(1)
    if (by == 0.0.fixed(1)) return "Nib: \"Right on average. Nib is very proud.\""
    return "Nib: \"$by ${settings.velocityUnit} ${if (off > 0) "over" else "under"} average. Nib did not touch it.\""
}
