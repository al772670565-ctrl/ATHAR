package com.example.spatial.model

import com.example.data.local.entity.RoomEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object SpatialModelCodec {

    fun buildDefaultRoomGeometry(
        room: RoomEntity,
        indexOnFloor: Int = 0,
        existingModelId: String? = null,
        version: Int = 1
    ): RoomGeometryModel {
        val width = room.widthMeters ?: 4.2f
        val length = room.lengthMeters ?: 3.6f
        val height = room.heightMeters ?: 2.8f
        val col = indexOnFloor % 2
        val row = indexOnFloor / 2
        val floorPosX = col * 4.8f
        val floorPosZ = row * 4.2f

        val hw = width / 2f
        val hl = length / 2f
        val northWallId = "w_north_${room.id.take(6)}"
        val eastWallId = "w_east_${room.id.take(6)}"
        val southWallId = "w_south_${room.id.take(6)}"
        val westWallId = "w_west_${room.id.take(6)}"

        val walls = listOf(
            SpatialWall(northWallId, -hw, -hl, hw, -hl, height),
            SpatialWall(eastWallId, hw, -hl, hw, hl, height),
            SpatialWall(southWallId, hw, hl, -hw, hl, height),
            SpatialWall(westWallId, -hw, hl, -hw, -hl, height)
        )
        val openings = listOf(
            SpatialOpening(
                id = "op_door_${room.id.take(6)}",
                wallId = southWallId,
                type = OpeningType.DOOR,
                offsetRatio = 0.5f,
                widthMeters = 0.95f,
                heightMeters = 2.05f,
                sillHeightMeters = 0f
            ),
            SpatialOpening(
                id = "op_win_${room.id.take(6)}",
                wallId = northWallId,
                type = OpeningType.WINDOW,
                offsetRatio = 0.5f,
                widthMeters = 1.3f,
                heightMeters = 1.1f,
                sillHeightMeters = 0.95f
            )
        )

        return RoomGeometryModel(
            roomId = room.id,
            modelId = existingModelId ?: room.modelId ?: "mdl_${UUID.randomUUID().toString().take(8)}",
            version = version,
            sourceType = "MANUAL",
            widthMeters = width,
            lengthMeters = length,
            heightMeters = height,
            floorPosX = floorPosX,
            floorPosZ = floorPosZ,
            walls = walls,
            openings = openings,
            scanCoveragePercent = 0,
            hasDepthData = false,
            incompleteParts = emptyList()
        )
    }

    fun rebuildRectangularWallsPreservingOpenings(
        base: RoomGeometryModel,
        newWidth: Float,
        newLength: Float,
        newHeight: Float
    ): RoomGeometryModel {
        val hw = newWidth.coerceIn(1.5f, 20f) / 2f
        val hl = newLength.coerceIn(1.5f, 20f) / 2f
        val h = newHeight.coerceIn(2.0f, 6.0f)

        val wallSpecs = listOf(
            Triple(-hw, -hl, Pair(hw, -hl)),
            Triple(hw, -hl, Pair(hw, hl)),
            Triple(hw, hl, Pair(-hw, hl)),
            Triple(-hw, hl, Pair(-hw, -hl))
        )

        val updatedWalls = wallSpecs.mapIndexed { idx, (sx, sz, end) ->
            val existing = base.walls.getOrNull(idx)
            SpatialWall(
                id = existing?.id ?: "w_${idx}_${base.roomId.take(6)}",
                startX = sx,
                startZ = sz,
                endX = end.first,
                endZ = end.second,
                height = h,
                thickness = existing?.thickness ?: 0.14f,
                isIncomplete = existing?.isIncomplete ?: false,
                confidence = existing?.confidence ?: 1.0f
            )
        }
        return base.copy(
            widthMeters = hw * 2f,
            lengthMeters = hl * 2f,
            heightMeters = h,
            walls = updatedWalls,
            incompleteParts = updatedWalls.filter { it.isIncomplete }.map { it.id }
        )
    }

    fun encode(model: RoomGeometryModel): String {
        val root = JSONObject().apply {
            put("roomId", model.roomId)
            put("modelId", model.modelId)
            put("version", model.version)
            put("sourceType", model.sourceType)
            put("widthMeters", model.widthMeters.toDouble())
            put("lengthMeters", model.lengthMeters.toDouble())
            put("heightMeters", model.heightMeters.toDouble())
            put("floorPosX", model.floorPosX.toDouble())
            put("floorPosZ", model.floorPosZ.toDouble())
            put("scanCoveragePercent", model.scanCoveragePercent)
            put("hasDepthData", model.hasDepthData)
            put("incompleteParts", JSONArray(model.incompleteParts))
            put("walls", JSONArray().apply {
                model.walls.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("startX", w.startX.toDouble())
                        put("startZ", w.startZ.toDouble())
                        put("endX", w.endX.toDouble())
                        put("endZ", w.endZ.toDouble())
                        put("height", w.height.toDouble())
                        put("thickness", w.thickness.toDouble())
                        put("isIncomplete", w.isIncomplete)
                        put("confidence", w.confidence.toDouble())
                    })
                }
            })
            put("openings", JSONArray().apply {
                model.openings.forEach { op ->
                    put(JSONObject().apply {
                        put("id", op.id)
                        put("wallId", op.wallId)
                        put("type", op.type.name)
                        put("offsetRatio", op.offsetRatio.toDouble())
                        put("widthMeters", op.widthMeters.toDouble())
                        put("heightMeters", op.heightMeters.toDouble())
                        put("sillHeightMeters", op.sillHeightMeters.toDouble())
                    })
                }
            })
        }
        return root.toString()
    }

    fun decode(json: String, fallbackRoom: RoomEntity? = null, indexOnFloor: Int = 0): RoomGeometryModel? {
        if (json.isBlank()) {
            return fallbackRoom?.let { buildDefaultRoomGeometry(it, indexOnFloor) }
        }
        return runCatching {
            val o = JSONObject(json)
            val wallsArray = o.optJSONArray("walls") ?: JSONArray()
            val walls = buildList {
                for (i in 0 until wallsArray.length()) {
                    val w = wallsArray.getJSONObject(i)
                    add(
                        SpatialWall(
                            id = w.getString("id"),
                            startX = w.getDouble("startX").toFloat(),
                            startZ = w.getDouble("startZ").toFloat(),
                            endX = w.getDouble("endX").toFloat(),
                            endZ = w.getDouble("endZ").toFloat(),
                            height = w.optDouble("height", 2.8).toFloat(),
                            thickness = w.optDouble("thickness", 0.14).toFloat(),
                            isIncomplete = w.optBoolean("isIncomplete", false),
                            confidence = w.optDouble("confidence", 1.0).toFloat()
                        )
                    )
                }
            }
            val openingsArray = o.optJSONArray("openings") ?: JSONArray()
            val openings = buildList {
                for (i in 0 until openingsArray.length()) {
                    val op = openingsArray.getJSONObject(i)
                    val type = runCatching {
                        OpeningType.valueOf(op.optString("type", OpeningType.DOOR.name))
                    }.getOrDefault(OpeningType.DOOR)
                    add(
                        SpatialOpening(
                            id = op.getString("id"),
                            wallId = op.getString("wallId"),
                            type = type,
                            offsetRatio = op.optDouble("offsetRatio", 0.5).toFloat(),
                            widthMeters = op.optDouble("widthMeters", 0.9).toFloat(),
                            heightMeters = op.optDouble("heightMeters", 2.0).toFloat(),
                            sillHeightMeters = op.optDouble("sillHeightMeters", 0.0).toFloat()
                        )
                    )
                }
            }
            val incompleteArray = o.optJSONArray("incompleteParts") ?: JSONArray()
            val incompleteParts = buildList {
                for (i in 0 until incompleteArray.length()) {
                    add(incompleteArray.getString(i))
                }
            }
            RoomGeometryModel(
                roomId = o.getString("roomId"),
                modelId = o.getString("modelId"),
                version = o.optInt("version", 1),
                sourceType = o.optString("sourceType", "MANUAL"),
                widthMeters = o.optDouble("widthMeters", 4.2).toFloat(),
                lengthMeters = o.optDouble("lengthMeters", 3.6).toFloat(),
                heightMeters = o.optDouble("heightMeters", 2.8).toFloat(),
                floorPosX = o.optDouble("floorPosX", 0.0).toFloat(),
                floorPosZ = o.optDouble("floorPosZ", 0.0).toFloat(),
                walls = walls,
                openings = openings,
                scanCoveragePercent = o.optInt("scanCoveragePercent", 0),
                hasDepthData = o.optBoolean("hasDepthData", false),
                incompleteParts = incompleteParts
            )
        }.getOrNull() ?: fallbackRoom?.let { buildDefaultRoomGeometry(it, indexOnFloor) }
    }
}
