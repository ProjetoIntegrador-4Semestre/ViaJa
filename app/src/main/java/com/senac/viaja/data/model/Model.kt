package com.senac.viaja.data.model



data class LoginRequest(
    val email: String,
    val senha: String
)

data class SignupRequest(
    val name: String,
    val email: String,
    val senha: String
)

data class ViajaUser(
    val id: Long,
    val email: String,
    val name: String?,
    val defaultMode: String? = null,
    val preferenceLevel: Int? = null
)

data class LoginResponse(
    val status: String,
    val message: String,
    val user: ViajaUser?
)

data class ApiResponse(
    val status: String,
    val message: String
)



data class AuthToken(
    val token: String,
    val user: ViajaUser
)

data class LocalImportRequest(val id: String)



data class Place(
    val id: String,
    val source: String?,
    val sourceId: String?,
    val name: String,
    val address: String?,
    val lat: Double?,
    val lng: Double?,
    val categories: List<String>?,
    val rating: Float?,
    val ratingCount: Int?,
    val price: Int?,
    val priceHint: String?,
    val photoUrl: String?,
    val openNow: Boolean?,
    val tags: List<String>?,
    val description: String?,
    val website: String? = null,
    val phone: String? = null,
    val openingHours: String? = null,
    val googleMapsUri: String? = null,
    val photoName: String? = null,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val photoAttribution: String? = null,
    val photoAttributionUri: String? = null,
    val localId: Long? = null,
    val photos: List<PlacePhoto>? = null
)



data class Trip(
    val id: String?,
    val userId: String,
    val name: String?,
    val mode: String?,
    val startDate: String?,
    val endDate: String?,
    val totalBudgetCents: Long?,
    val status: String?,
    val cityId: Long? = null
)

data class TripRequest(
    val userId: Long,
    val name: String,
    val mode: String,
    val startDate: String?,
    val endDate: String?,
    val budgetCents: Long?,
    val cityId: Long? = null,
    val status: String? = null,
    val clientRequestId: String? = null
)

data class TripResponse(
    val id: String,
    val userId: String,
    val name: String,
    val mode: String,
    val startDate: String?,
    val endDate: String?,
    val totalBudgetCents: Long?,
    val status: String,
    val cityId: Long? = null
)



data class SavedItem(
    val id: String?,
    val userId: String,
    val localId: String,
    val place: Place? = null
)

data class SavedLocal(
    val id: String?,
    val userId: Long,
    val localId: Long,
    val createdAt: String?
)



data class Interest(
    val id: Long?,
    val name: String?,
    val category: String?
)



data class Review(
    val id: Long?,
    val localId: Long?,
    val rating: Int?,
    val comment: String?,
    val createdAt: String?
)



data class City(
    val id: Long?,
    val name: String?,
    val state: String?,
    val country: String?,
    val imageUrl: String?
)



data class TripLocal(
    val tripId: Long?,
    val localId: Long?,
    val day: Int?,
    val orderIndex: Int?,
    val note: String?,
    val scheduledTime: String? = null,
    val completed: Boolean = false
)

data class StopSchedule(val scheduledTime: String?, val completed: Boolean)



data class TripMemo(
    val id: Long?,
    val tripId: Long?,
    val localId: Long?,
    val note: String?,
    val createdAt: String?
)



data class TripNote(
    val id: Long?,
    val tripId: Long?,
    val note: String?,
    val createdAt: String?
)



data class Media(
    val id: Long?,
    val entityType: String?,
    val entityId: Long?,
    val url: String?,
    val type: String?
)


data class SavedPage(
    @com.google.gson.annotations.SerializedName("_embedded") val embedded: SavedEmbedded?,
    val page: PageMetadata
)

data class SavedEmbedded(val savedLocals: List<SavedItem>?)
data class PageMetadata(val totalPages: Int)
data class SavePlaceRequest(val localId: Long)

data class TripPage(
    @com.google.gson.annotations.SerializedName("_embedded") val embedded: TripEmbedded?,
    val page: PageMetadata
)
data class TripEmbedded(val trips: List<Trip>?)
data class CityPage(
    @com.google.gson.annotations.SerializedName("_embedded") val embedded: CityEmbedded?,
    val page: PageMetadata
)
data class CityEmbedded(val cityList: List<City>?)

data class TripNotesPage(val _embedded: TripNotesEmbedded?, val page: PageMetadata? = null)

data class TripNotesEmbedded(
    @com.google.gson.annotations.SerializedName(value = "tripNoteList", alternate = ["tripNotes"])
    val notes: List<TripNote>?
)

data class CatalogPlace(val id: String, val name: String, val lat: Double?, val lng: Double?)

data class CatalogPlacePage(
    @com.google.gson.annotations.SerializedName("_embedded")
    val embedded: CatalogPlaceEmbedded?
)

data class CatalogPlaceEmbedded(val localList: List<CatalogPlace>?)

data class StripeHostedUrl(val url: String)

data class StripeSubscription(
    val status: String,
    val premiumActive: Boolean,
    val paidUntil: String?,
    val cancelAtPeriodEnd: Boolean,
    val canManage: Boolean
)

data class ItineraryEntry(
    val localId: Long,
    val day: Int,
    val orderIndex: Int,
    val note: String?,
    val scheduledTime: String?,
    val completed: Boolean
)

data class ItinerarySaveRequest(val expected: List<ItineraryEntry>, val stops: List<ItineraryEntry>)

data class ItineraryPlace(val id: Long, val name: String)

data class NotebookNote(val id: Long, val note: String?, val requestId: String? = null)
data class NoteWrite(val note: String, val requestId: String? = null)
data class MemoWrite(val tripId: Long, val localId: Long, val note: String, val requestId: String? = null)
data class ChecklistItem(val id: String, val tripId: Long, val label: String, val completed: Boolean)
data class ChecklistWrite(val label: String, val completed: Boolean)

data class TripExpense(
    val id: String,
    val tripId: Long,
    val description: String,
    val amountCents: Long,
    val expenseDate: String,
    val category: String,
    val reimbursement: String,
    val version: Long,
    val hasReceipt: Boolean = false
)

data class ExpenseWrite(
    val description: String,
    val amountCents: Long,
    val expenseDate: String,
    val category: String,
    val reimbursement: String,
    val version: Long?
)

data class ExpenseReport(
    val expenses: List<TripExpense>,
    val totalCents: Long,
    val budgetCents: Long?,
    val remainingCents: Long?,
    val categoryTotals: Map<String, Long>,
    val reimbursableCents: Long,
    val reimbursedCents: Long
)

data class PhotoAuthor(val displayName: String?, val uri: String?)
data class PlacePhoto(val name: String, val authors: List<PhotoAuthor>?, val googleMapsUri: String? = null)
