package com.andalushospital.warddoctor.data.model

import com.andalushospital.warddoctor.data.entity.FloorConfigEntity

/**
 * Default hospital topology for Al-Andalus Hospital, plus dynamic helpers
 * supporting user-added floors and custom room counts for any hospital.
 */
object HospitalTopology {
    const val DEFAULT_HOSPITAL_NAME = "Al-Andalus Hospital"

    fun defaultAlAndalusFloors(): List<FloorConfigEntity> = listOf(
        FloorConfigEntity(
            floorNumber = 5,
            title = "5th Floor",
            shortTitle = "Floor 5",
            roomCount = 16,
            roomBase = 500,
            sortOrder = 1,
            isDefault = true
        ),
        FloorConfigEntity(
            floorNumber = 6,
            title = "6th Floor",
            shortTitle = "Floor 6",
            roomCount = 16,
            roomBase = 600,
            sortOrder = 2,
            isDefault = true
        ),
        FloorConfigEntity(
            floorNumber = 7,
            title = "7th Floor",
            shortTitle = "Floor 7",
            roomCount = 16,
            roomBase = 700,
            sortOrder = 3,
            isDefault = true
        ),
        FloorConfigEntity(
            floorNumber = 10,
            title = "10th Floor",
            shortTitle = "Floor 10",
            roomCount = 11,
            roomBase = 1000,
            sortOrder = 4,
            isDefault = true
        )
    )

    fun ordinalFloorTitle(floorNumber: Int): String {
        val suffix = when {
            floorNumber % 100 in 11..13 -> "th"
            floorNumber % 10 == 1 -> "st"
            floorNumber % 10 == 2 -> "nd"
            floorNumber % 10 == 3 -> "rd"
            else -> "th"
        }
        return "${floorNumber}${suffix} Floor"
    }

    fun floorForRoom(roomNumber: Int, floors: List<FloorConfigEntity>): FloorConfigEntity? =
        floors.firstOrNull { roomNumber in it.roomNumbers }

    fun findFloor(floorNumber: Int, floors: List<FloorConfigEntity>): FloorConfigEntity =
        floors.firstOrNull { it.floorNumber == floorNumber }
            ?: floors.firstOrNull()
            ?: defaultAlAndalusFloors().first()
}
