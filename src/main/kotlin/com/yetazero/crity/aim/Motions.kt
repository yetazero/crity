package com.yetazero.crity.aim

import com.hypixel.hytale.math.shape.Box
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.server.core.asset.type.projectile.config.Projectile
import com.hypixel.hytale.server.core.modules.collision.CollisionModuleConfig
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.modules.physics.SimplePhysicsProvider
import com.hypixel.hytale.server.core.modules.physics.component.Velocity
import com.hypixel.hytale.server.core.modules.physics.util.ForceProvider
import com.hypixel.hytale.server.core.modules.physics.util.ForceProviderStandardState
import com.hypixel.hytale.server.core.modules.physics.util.PhysicsBodyState
import com.hypixel.hytale.server.core.modules.physics.util.PhysicsBodyStateUpdaterSymplecticEuler
import com.hypixel.hytale.server.core.modules.physics.util.PhysicsMath
import com.hypixel.hytale.server.core.modules.projectile.component.HitSphere
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsConfig
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsProvider
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsProvider.STATE
import org.joml.Vector3d

interface Motion {
    val position: Vector3d
    fun step(seconds: Double): Landing?
}

class OpenAir(private val body: Body, launch: Launch) : Motion {
    private val forces = body.forces()
    private val mass = forces.entity.getMass(body.box.volume)
    private val providers = arrayOf<ForceProvider>(forces.entity)
    private val state = ForceProviderStandardState().apply { nextTickVelocity.set(launch.velocity) }
    private val updater = PhysicsBodyStateUpdaterSymplecticEuler()
    private val before = PhysicsBodyState()
    private val after = PhysicsBodyState()
    private val velocity = Vector3d()
    private val movement = Vector3d()
    private var pitch = launch.pitch
    override val position = Vector3d(launch.start)

    override fun step(seconds: Double): Landing? {
        state.convertToForces(seconds, mass)
        state.updateVelocity(velocity)
        if (slow(seconds) && state.externalForce.lengthSquared() == 0.0) velocity.zero()
        before.position.set(position)
        before.velocity.set(velocity)
        forces.entity.setForceProviderStandardState(state)
        updater.update(before, after, mass, seconds, false, providers)
        velocity.set(after.velocity)
        movement.set(velocity).mul(seconds)
        state.clear()
        if (slow(seconds)) velocity.zero()
        if (movement.lengthSquared() == 0.0) return Landing(Vector3d(position), null)
        state.displacedMass = 0.0
        state.dragCoefficient = forces.drag
        state.gravity = body.gravity
        position.add(movement)
        turn(seconds)
        return null
    }

    private fun turn(seconds: Double) {
        val damping = body.damping ?: return
        val x = after.velocity.x
        val z = after.velocity.z
        if (x * x + z * z <= CollisionModuleConfig.MOVEMENT_THRESHOLD_SQUARED) return
        val most = (velocity.lengthSquared() * seconds * damping.turnPerSpeed).toFloat()
        val delta = PhysicsMath.normalizeTurnAngle(PhysicsMath.pitchFromDirection(x, velocity.y, z) - pitch).coerceIn(-most, most)
        pitch += delta
        state.externalForce.fma(delta * -damping.strength, after.velocity)
    }

    private fun slow(seconds: Double) = velocity.lengthSquared() * seconds * seconds < CollisionModuleConfig.MOVEMENT_THRESHOLD_SQUARED
}

class LegacyMotion(projectile: Projectile, box: Box, launch: Launch, private val around: Surroundings) : Motion {
    private val physics = SimplePhysicsProvider().apply {
        setProvideCharacterCollisions(true)
        initialize(projectile, BoundingBox(box))
        setCreatorId(around.shooterId)
        setVelocity(launch.velocity)
    }
    private val transform = TransformComponent(Vector3d(launch.start), Rotation3f(launch.pitch, 0f, 0f))
    private val velocity = Velocity()
    override val position: Vector3d get() = transform.position

    override fun step(seconds: Double): Landing? {
        val struck = physics.tick(seconds, velocity, around.world, transform, null, around.buffer)
        return if (struck != null || physics.isImpacted || physics.isResting) Landing(Vector3d(position), struck) else null
    }
}

class StandardMotion(private val config: StandardPhysicsConfig, private val box: Box, private val sphere: HitSphere?, launch: Launch,
                     private val around: Surroundings) : Motion {
    private val physics = StandardPhysicsProvider(BoundingBox(box), around.shooterId, config, Vector3d(launch.velocity), true)
    private val rotation = Rotation3f(launch.pitch, 0f, 0f)
    private val mass = physics.forceProviderEntity.getMass(box.volume)
    override val position: Vector3d = physics.position.set(launch.start)

    override fun step(seconds: Double): Landing? {
        if (physics.state == STATE.RESTING) return Landing(Vector3d(position), null)
        physics.setWorld(around.world)
        val velocity = physics.velocity
        val movement = physics.movement
        val forces = physics.forceProviderStandardState
        forces.convertToForces(seconds, mass)
        forces.updateVelocity(velocity)
        if (moving(velocity, seconds) || forces.externalForce.lengthSquared() > 0) physics.state = STATE.ACTIVE else velocity.zero()
        physics.stateBefore.position.set(position)
        physics.stateBefore.velocity.set(velocity)
        physics.forceProviderEntity.setForceProviderStandardState(forces)
        physics.stateUpdater.update(physics.stateBefore, physics.stateAfter, mass, seconds, physics.isOnGround, physics.forceProviders)
        velocity.set(physics.stateAfter.velocity)
        movement.set(velocity).mul(seconds)
        forces.clear()
        if (moving(velocity, seconds)) physics.state = STATE.ACTIVE else velocity.zero()
        val reach = creatures()
        castBlocks(reach)
        return afterCollisions(seconds)
    }

    private fun creatures(): Double {
        if (!physics.isProvidesCharacterCollisions) return 1.0
        val creatures = physics.entityCollisionProvider
        val reach = if (sphere != null) creatures.computeNearestSphere(around.buffer, position, physics.movement, sphere.centerOffset, sphere.radius, null, around.shooter)
            else creatures.computeNearest(around.buffer, box, position, physics.movement, null, around.shooter)
        return if (reach < 0 || reach > 1) 1.0 else reach
    }

    private fun castBlocks(reach: Double) {
        val movement = physics.movement
        physics.isBounced = false
        physics.setOnGround(false)
        physics.moveOutOfSolidVelocity.zero()
        physics.isMovedInsideSolid = false
        physics.displacedMass = 0.0
        physics.subSurfaceVolume = 0.0
        physics.enterFluid = Double.MAX_VALUE
        physics.leaveFluid = -Double.MAX_VALUE
        physics.collisionStart = reach
        physics.contactPosition.set(position).fma(reach, movement)
        physics.contactNormal.zero()
        physics.isSliding = true
        val from = Vector3d(position)
        physics.nextMovement.zero()
        while (physics.isSliding && movement.lengthSquared() > 0) {
            physics.contactPosition.set(from).fma(physics.collisionStart, movement)
            physics.isSliding = false
            physics.blockCollisionProvider.cast(around.world, box, from, movement, physics, physics.triggerTracker, reach)
            movement.set(physics.nextMovement)
            from.set(physics.contactPosition)
        }
        movement.set(from).add(physics.nextMovement).sub(position)
        physics.fluidTracker.reset()
    }

    private fun afterCollisions(seconds: Double): Landing? {
        val velocity = physics.velocity
        val forces = physics.forceProviderStandardState
        val density = if (physics.displacedMass > 0) physics.displacedMass / physics.subSurfaceVolume else PhysicsMath.DENSITY_AIR
        if (physics.isMovedInsideSolid) {
            position.fma(seconds, physics.moveOutOfSolidVelocity)
            velocity.set(physics.moveOutOfSolidVelocity)
            settle(density)
            physics.entityCollisionProvider.clear()
            return null
        }
        var clip = if (physics.isBounced) physics.collisionStart else 1.0
        var enteringWater = false
        if (!physics.isInFluid && physics.enterFluid < physics.collisionStart) {
            physics.isInFluid = true
            clip = physics.enterFluid
            physics.velocityExtremaCount = StandardPhysicsProvider.WATER_DETECTION_EXTREMA_COUNT
            enteringWater = true
        } else if (physics.isInFluid && physics.leaveFluid < physics.collisionStart) {
            physics.isInFluid = false
            clip = physics.leaveFluid
            physics.velocityExtremaCount = StandardPhysicsProvider.WATER_DETECTION_EXTREMA_COUNT
        }
        if (clip > 0 && clip < 1) {
            physics.stateUpdater.update(physics.stateBefore, physics.stateAfter, mass, seconds * clip, physics.isOnGround, physics.forceProviders)
            velocity.set(physics.stateAfter.velocity)
        }
        if (physics.isInFluid && physics.subSurfaceVolume < box.volume && physics.velocityExtremaCount > 0 &&
            physics.stateBefore.velocity.y * physics.stateAfter.velocity.y <= 0) physics.decrementVelocityExtremaCount()
        if (physics.isSwimming) forces.externalForce.y -= physics.stateAfter.velocity.y * (config.swimmingDampingFactor / mass)
        if (enteringWater) forces.externalImpulse.fma(-config.hitWaterImpulseLoss * mass, physics.stateAfter.velocity)
        settle(density)
        val entities = physics.entityCollisionProvider
        if (entities.count > 0) {
            val contact = entities.getContact(0)
            val struck = contact.entityReference
            position.set(contact.collisionPoint)
            physics.state = STATE.INACTIVE
            entities.clear()
            return Landing(Vector3d(position), struck)
        }
        if (physics.isBounced) return bounce(seconds)
        position.add(physics.movement)
        finish(seconds)
        return null
    }

    private fun bounce(seconds: Double): Landing? {
        val velocity = physics.velocity
        val normal = physics.contactNormal
        position.set(physics.contactPosition)
        physics.incrementBounces()
        SimplePhysicsProvider.computeReflectedVector(velocity, normal, velocity)
        val most = config.bounceCount
        if (most == ANY || physics.bounces <= most) velocity.mul(config.bounciness)
        var rested = false
        if ((most != ANY && physics.bounces > most) || velocity.lengthSquared() * seconds * seconds < config.bounceLimit * config.bounceLimit) {
            val ground = normal.x == 0.0 && normal.y == 1.0 && normal.z == 0.0
            if (!config.isAllowRolling && (config.isSticksVertically || ground)) {
                physics.state = STATE.RESTING
                physics.setOnGround(ground)
                physics.clearBounced()
                rested = true
            }
            if (config.isAllowRolling) {
                velocity.y = 0.0
                velocity.mul(config.rollingFrictionFactor)
                physics.setOnGround(ground)
            } else velocity.zero()
        }
        finish(seconds)
        return if (rested) Landing(Vector3d(position), null) else null
    }

    private fun settle(density: Double) {
        val forces = physics.forceProviderStandardState
        forces.displacedMass = physics.displacedMass
        forces.dragCoefficient = physics.getDragCoefficient(density)
        forces.gravity = config.gravity
    }

    private fun finish(seconds: Double) {
        physics.rotateBody(seconds, rotation)
        physics.entityCollisionProvider.clear()
    }

    private fun moving(velocity: Vector3d, seconds: Double) =
        velocity.lengthSquared() * seconds * seconds >= CollisionModuleConfig.MOVEMENT_THRESHOLD_SQUARED

    private companion object {
        const val ANY = -1
    }
}
