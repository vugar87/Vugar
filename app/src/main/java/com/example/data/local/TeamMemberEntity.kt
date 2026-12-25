package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "team_members")
data class TeamMemberEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val displayOrder: Int
)

object DefaultRoster {
    val members: List<TeamMemberEntity> = listOf(
        TeamMemberEntity(id = 1, name = "Aslı", displayOrder = 1),
        TeamMemberEntity(id = 2, name = "Ezgi", displayOrder = 2),
        TeamMemberEntity(id = 3, name = "Bora", displayOrder = 3),
        TeamMemberEntity(id = 4, name = "Vugar", displayOrder = 4),
        TeamMemberEntity(id = 5, name = "Ulaş", displayOrder = 5),
        TeamMemberEntity(id = 6, name = "Deniz", displayOrder = 6),
        TeamMemberEntity(id = 7, name = "İdil", displayOrder = 7),
        TeamMemberEntity(id = 8, name = "Cansu", displayOrder = 8),
        TeamMemberEntity(id = 9, name = "Yaren", displayOrder = 9),
        TeamMemberEntity(id = 10, name = "Aynura", displayOrder = 10),
        TeamMemberEntity(id = 11, name = "Aylin", displayOrder = 11),
        TeamMemberEntity(id = 12, name = "Alihan", displayOrder = 12),
    )
}
