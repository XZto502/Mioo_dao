package com.mioo.dao.ui.screens.forum

import com.mioo.dao.data.model.TIMELINE_GROUP_ID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumGroupExpandStateTest {

    @Test
    fun timelineGroupUsesPersistedTimelineFlagIndependentlyOfExpandedGroups() {
        assertTrue(
            isForumGroupExpanded(
                groupId = TIMELINE_GROUP_ID,
                timelineGroupExpanded = true,
                expandedForumGroups = emptyList()
            )
        )
        assertFalse(
            isForumGroupExpanded(
                groupId = TIMELINE_GROUP_ID,
                timelineGroupExpanded = false,
                expandedForumGroups = listOf(TIMELINE_GROUP_ID, "1")
            )
        )
    }

    @Test
    fun normalGroupsDependOnlyOnExpandedForumGroupsList() {
        assertTrue(
            isForumGroupExpanded(
                groupId = "1",
                timelineGroupExpanded = false,
                expandedForumGroups = listOf("1", "2")
            )
        )
        assertFalse(
            isForumGroupExpanded(
                groupId = "3",
                timelineGroupExpanded = true,
                expandedForumGroups = listOf("1", "2")
            )
        )
    }
}
