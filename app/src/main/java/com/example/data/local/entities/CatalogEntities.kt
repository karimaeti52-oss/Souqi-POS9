package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.sync.newUuid

@Entity(
    tableName = "currencies",
    indices = [Index(value = ["code"], unique = true)]
)
data class CurrencyEntity(
    @PrimaryKey val id: String = newUuid(),
    val code: String,
    val nameAr: String,
    val symbol: String,
    val exchangeRateToBase: Double,
    val isBase: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String = newUuid(),
    val name: String,
    val colorHex: String = "#0B6E5C",
    val iconName: String = "category",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false
)

@Entity(tableName = "units")
data class UnitEntity(
    @PrimaryKey val id: String = newUuid(),
    val name: String,
    val symbol: String,
    val isBaseUnit: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false
)
