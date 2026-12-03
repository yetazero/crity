package com.yetazero.crity.aim

import com.hypixel.hytale.math.shape.Box
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.protocol.Direction
import com.hypixel.hytale.server.core.asset.type.model.config.Model
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset
import com.hypixel.hytale.server.core.asset.type.projectile.config.Projectile
import com.hypixel.hytale.server.core.entity.entities.ProjectileComponent
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox
import com.hypixel.hytale.server.core.modules.physics.SimplePhysicsProvider
import com.hypixel.hytale.server.core.modules.physics.util.ForceProviderEntity
import com.hypixel.hytale.server.core.modules.physics.util.PhysicsMath
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileHitBoxMath
import com.hypixel.hytale.server.core.modules.projectile.component.HitSphere
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsConfig
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsProvider
import org.joml.Vector3d

class Launch(val start: Vector3d, val velocity: Vector3d, val pitch: Float = 0f)

fun interface Spawn {
    fun launch(eye: Vector3d, direction: Vector3d): Launch
}

class Aim(private val ignorePitch: Boolean = false, private val ignoreYaw: Boolean = false, private val turn: Direction? = null) {
    fun rotation(direction: Vector3d): Rotation3f = Rotation3f().apply {
        setYaw(PhysicsMath.normalizeTurnAngle(PhysicsMath.headingFromDirection(direction.x, direction.z)))
        setPitch(PhysicsMath.pitchFromDirection(direction.x, direction.y, direction.z))
        if (ignorePitch) setPitch(0f)
        if (ignoreYaw) setYaw(0f)
        turn?.let { add(it.pitch, it.yaw, it.roll) }
    }
}

class Damping(val strength: Double, val turnPerSpeed: Float)

class Forces(val entity: ForceProviderEntity, val drag: Double)

class Body(
    val box: Box,
    val gravity: Double,
    val damping: Damping?,
    val forces: () -> Forces,
    val inWorld: (Launch, Surroundings) -> Motion
) {
    companion object {
        private val FORCES = SimplePhysicsProvider::class.java.getDeclaredField("forceProviderEntity").apply { isAccessible = true }
        private val DRAG_MULTIPLIER = SimplePhysicsProvider::class.java.getDeclaredField("dragMultiplier").apply { isAccessible = true }
        private val DRAG_OFFSET = SimplePhysicsProvider::class.java.getDeclaredField("dragOffset").apply { isAccessible = true }
        private const val DAMPED = "VelocityDamped"

        private fun setting(physics: StandardPhysicsConfig, name: String): Any? =
            StandardPhysicsConfig::class.java.getDeclaredField(name).apply { isAccessible = true }.get(physics)

        fun standard(physics: StandardPhysicsConfig, box: Box, sphere: HitSphere? = null): Body {
            val damping = Damping(setting(physics, "rotationForce") as Double, setting(physics, "speedRotationFactor") as Float)
                .takeIf { setting(physics, "computePitch") == true && (setting(physics, "rotationMode") as Enum<*>?)?.name == DAMPED }
            val forces = {
                StandardPhysicsProvider(BoundingBox(box), null, physics, Vector3d(), true)
                    .let { Forces(it.forceProviderEntity, it.getDragCoefficient(PhysicsMath.DENSITY_AIR)) }
            }
            return Body(box, physics.gravity, damping, forces) { launch, around -> StandardMotion(physics, box, sphere, launch, around) }
        }

        fun legacy(projectile: Projectile, box: Box): Body {
            val damping = Damping(projectile.dampingRotation, projectile.rotationSpeedVelocityRatio.toFloat())
                .takeIf { projectile.isComputePitch && projectile.rotationMode?.name == DAMPED }
            val forces = {
                val provider = SimplePhysicsProvider().apply { initialize(projectile, BoundingBox(box)) }
                val drag = DRAG_MULTIPLIER.getDouble(provider) * PhysicsMath.DENSITY_AIR + DRAG_OFFSET.getDouble(provider)
                Forces(FORCES.get(provider) as ForceProviderEntity, drag)
            }
            return Body(box, projectile.gravity, damping, forces) { launch, around -> LegacyMotion(projectile, box, launch, around) }
        }
    }
}

object Projectiles {
    private const val FALLBACK = 0.1
    private val USES_MODEL_SCALE = ProjectileConfig::class.java.getDeclaredField("useModelScale").apply { isAccessible = true }

    fun standard(charge: Float, config: ProjectileConfig, physics: StandardPhysicsConfig, aim: Aim): Shot {
        val asset = config.modelAsset
        val model = if (USES_MODEL_SCALE.getBoolean(config) && asset != null) Model.createScaledModel(asset, (asset.minScale + asset.maxScale) / 2, null)
            else config.createSpawnModel(null, 1f)
        val modelBox = model.boundingBox ?: Box(Vector3d(-FALLBACK), Vector3d(FALLBACK))
        val box = if (config.hitBoxScale == 1f && config.minimumHitBoxDimension == 0f) modelBox
            else ProjectileHitBoxMath.scaleAroundCenter(modelBox, config.hitBoxScale.toDouble(), config.minimumHitBoxDimension.toDouble())
        val sphere = config.hitSphere?.let { HitSphere(it.radius * model.scale, Vector3d(modelBox.min).add(modelBox.max).mul(0.5)) }
        val spawn = Spawn { eye, direction ->
            val view = aim.rotation(direction)
            val facing = PhysicsMath.vectorFromAngles(view.yaw(), view.pitch(), Vector3d())
            val rotation = Aim(turn = config.spawnRotationOffset).rotation(facing)
            val heading = PhysicsMath.vectorFromAngles(rotation.yaw(), rotation.pitch(), Vector3d())
            Launch(Vector3d(eye).add(config.getCalculatedOffset(rotation.pitch(), rotation.yaw())), heading.mul(config.launchForce), rotation.pitch())
        }
        return Shot(charge, config.launchForce, Body.standard(physics, box, sphere), spawn, Blasts.of(config), Blasts.fuse(config), config, aim)
    }

    fun legacy(charge: Float, projectile: Projectile, aim: Aim): Shot {
        val box = ModelAsset.getAssetMap().getAsset(projectile.appearance)?.let { Model.createUnitScaleModel(it).boundingBox }
            ?: Box.horizontallyCentered(projectile.radius, projectile.height, projectile.radius)
        val spawn = Spawn { eye, direction ->
            val rotation = aim.rotation(direction)
            val offset = Vector3d()
            ProjectileComponent.computeStartOffset(projectile.isPitchAdjustShot, projectile.verticalCenterShot, projectile.horizontalCenterShot, projectile.depthShot,
                rotation.yaw(), rotation.pitch(), offset)
            val velocity = PhysicsMath.vectorFromAngles(rotation.yaw(), rotation.pitch(), Vector3d()).normalize(projectile.muzzleVelocity)
            Launch(Vector3d(eye).add(offset), velocity, rotation.pitch())
        }
        return Shot(charge, projectile.muzzleVelocity, Body.legacy(projectile, box), spawn, projectile.explosionConfig?.let { Blasts.of(it) }, source = projectile, aim = aim)
    }
}
