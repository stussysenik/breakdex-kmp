package com.breakdex.shared.db

/**
 * Review domain types — FSRS cards, the review ledger, decks, battle results
 * (store task 1.2).
 *
 * Timestamps are epoch-milliseconds (Long). See store NOTES.md N1.
 */

data class FsrsCard(
  val entityId: String,
  val entityType: String = "move",
  val stability: Double = 0.0,
  val difficulty: Double = 0.0,
  val due: Long,
  val lastReview: Long? = null,
  val reps: Int = 0,
  val lapses: Int = 0,
  val fsrsState: Int = 0,
)

data class Review(
  val id: String,
  val rating: String,
  val reviewType: String,
  val reviewedAt: Long,
  val moveId: String? = null,
  val comboId: String? = null,
  val entityIdSnapshot: String? = null,
  val entityType: String? = null,
  val entityDisplayName: String? = null,
  val entityCategory: String? = null,
  val fsrsPreState: Int? = null,
  val fsrsPostState: Int? = null,
)

data class Deck(
  val id: String,
  val name: String,
  val deckType: String = "smart",
  val filterCriteria: String? = null,
  val sessionSize: Int? = null,
  val createdAt: Long,
  val updatedAt: Long,
  val deletedAt: Long? = null,
)

data class DeckMove(
  val deckId: String,
  val moveId: String,
  val updatedAt: Long? = null,
  val deletedAt: Long? = null,
)

data class BattleResult(
  val id: String,
  val score: Int,
  val movesReviewed: Int,
  val goodCount: Int,
  val hardCount: Int,
  val againCount: Int,
  val longestStreak: Int,
  val difficulty: String,
  val playedAt: Long,
)

// --- Mappers ------------------------------------------------------------------

fun Fsrs_cards.toDomain(): FsrsCard = FsrsCard(
  entityId = entity_id,
  entityType = entity_type,
  stability = stability,
  difficulty = difficulty,
  due = due,
  lastReview = last_review,
  reps = reps.toInt(),
  lapses = lapses.toInt(),
  fsrsState = fsrs_state.toInt(),
)

fun Reviews.toDomain(): Review = Review(
  id = id,
  rating = rating,
  reviewType = review_type,
  reviewedAt = reviewed_at,
  moveId = move_id,
  comboId = combo_id,
  entityIdSnapshot = entity_id_snapshot,
  entityType = entity_type,
  entityDisplayName = entity_display_name,
  entityCategory = entity_category,
  fsrsPreState = fsrs_pre_state?.toInt(),
  fsrsPostState = fsrs_post_state?.toInt(),
)

fun Decks.toDomain(): Deck = Deck(
  id = id,
  name = name,
  deckType = deck_type,
  filterCriteria = filter_criteria,
  sessionSize = session_size?.toInt(),
  createdAt = created_at,
  updatedAt = updated_at,
  deletedAt = deleted_at,
)

fun Deck_moves.toDomain(): DeckMove = DeckMove(
  deckId = deck_id,
  moveId = move_id,
  updatedAt = updated_at,
  deletedAt = deleted_at,
)

fun Battle_results.toDomain(): BattleResult = BattleResult(
  id = id,
  score = score.toInt(),
  movesReviewed = moves_reviewed.toInt(),
  goodCount = good_count.toInt(),
  hardCount = hard_count.toInt(),
  againCount = again_count.toInt(),
  longestStreak = longest_streak.toInt(),
  difficulty = difficulty,
  playedAt = played_at,
)
