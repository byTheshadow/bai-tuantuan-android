package com.baituantuan.pet.game

data class CatchStarsSession(val score: Int = 0, val remainingSeconds: Int = 30, val isRunning: Boolean = false)
interface CatchStarsGame { fun start(): CatchStarsSession; fun catchStar(): CatchStarsSession; fun stop(): CatchStarsSession }
