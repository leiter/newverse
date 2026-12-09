package com.together.newverse.data.repository

import com.together.newverse.data.firebase.DbRoot
import com.together.newverse.data.firebase.ThemeNodes
import com.together.newverse.domain.repository.StoredTheme
import com.together.newverse.domain.repository.ThemeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class GitLiveThemeRepository : ThemeRepository {

    override fun observeTheme(sellerId: String): Flow<StoredTheme> {
        if (sellerId.isEmpty()) return flowOf(StoredTheme.None)
        return DbRoot.reference("brand").child(sellerId).child("theme").valueEvents
            .map { snapshot -> ThemeNodes.themeFromValue(snapshot.value) }
    }
}
