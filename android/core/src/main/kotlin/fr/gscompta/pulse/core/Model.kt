package fr.gscompta.pulse.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Montants en CENTIMES (Long). Quantités en unité de base (g, mL ou unité). Dates AAAA-MM-JJ.

const val SCHEMA = 1

@Serializable enum class QtyUnit(val base: String, val big: String?) { G("g", "kg"), ML("mL", "L"), U("u", null) }
@Serializable enum class Method(val label: String) { CASH("Espèces"), CARD("Carte"), TRANSFER("Virement") }
enum class Account { CASH, BANK }
val Method.account get() = if (this == Method.CASH) Account.CASH else Account.BANK

@Serializable enum class OrderStatus { PENDING, DELIVERED }
@Serializable enum class PurchaseStatus { ORDERED, RECEIVED }
@Serializable enum class PayKind { IN, REFUND }
@Serializable enum class AdjReason(val label: String) { INITIAL("Stock initial"), INVENTAIRE("Inventaire"), CASSE("Casse"), PERTE("Perte"), AUTRE("Autre") }

@Serializable data class Settings(
    var openingDate: String = "2026-01-01", var openingCash: Long = 0, var openingBank: Long = 0,
    var allowNegativeStock: Boolean = false, var autoLockMin: Int = 3, var allowScreenshots: Boolean = false
)
@Serializable data class Client(val id: String, val seq: Int, var name: String, var phone: String = "", var address: String = "", var mergedInto: String? = null)
@Serializable data class Preset(val qty: Double, val price: Long)
@Serializable data class Product(
    val id: String, val seq: Int, var name: String, var category: String = "", var unit: QtyUnit = QtyUnit.G,
    var presets: List<Preset> = emptyList(), var lowStock: Double = 0.0, var archived: Boolean = false
)
@Serializable data class Supplier(val id: String, val seq: Int, var name: String, var phone: String = "")
@Serializable data class Line(val productId: String, val qty: Double, val price: Long)
@Serializable data class Order(
    val id: String, val seq: Int, var date: String, var clientId: String?, var address: String, var lines: List<Line>,
    var status: OrderStatus, var deliveredDate: String? = null, var deliveredSeq: Int? = null,
    var deleted: Boolean = false, var note: String = ""
)
@Serializable data class Payment(
    val id: String, val seq: Int, val date: String, var clientId: String?, val amount: Long, val method: Method,
    val kind: PayKind = PayKind.IN, var cancelled: Boolean = false, var cancelReason: String? = null
)
@Serializable data class Allocation(
    val id: String, val seq: Int, val date: String, val paymentId: String, val orderId: String, var amount: Long,
    var cancelled: Boolean = false, var cancelReason: String? = null
)
@Serializable data class Purchase(
    val id: String, val seq: Int, val date: String, val supplierId: String, val productId: String, val qty: Double, val totalCost: Long,
    var status: PurchaseStatus = PurchaseStatus.ORDERED, var receivedDate: String? = null, var receivedSeq: Int? = null, var deleted: Boolean = false
)
@Serializable data class SupplierPayment(
    val id: String, val seq: Int, val date: String, val supplierId: String, val amount: Long, val method: Method,
    var cancelled: Boolean = false, var cancelReason: String? = null
)
@Serializable data class Expense(
    val id: String, val seq: Int, val date: String, val label: String, val category: String, val amount: Long, val method: Method, var deleted: Boolean = false
)
@Serializable data class Adjustment(
    val id: String, val seq: Int, val date: String, val productId: String, val qty: Double, val reason: AdjReason, val unitCost: Double? = null, val note: String = ""
)
@Serializable data class Return(
    val id: String, val seq: Int, val date: String, val orderId: String, val productId: String, val qty: Double, val amount: Long,
    val restock: Boolean, var deleted: Boolean = false
)
@Serializable data class Transfer(val id: String, val seq: Int, val date: String, val from: Account, val to: Account, val amount: Long)
@Serializable data class Audit(val at: String, val seq: Int, val action: String, val ref: String?)

@Serializable data class State(
    val schema: Int = SCHEMA,
    var seq: Int = 0,
    var settings: Settings = Settings(),
    val clients: MutableList<Client> = mutableListOf(),
    val products: MutableList<Product> = mutableListOf(),
    val suppliers: MutableList<Supplier> = mutableListOf(),
    val orders: MutableList<Order> = mutableListOf(),
    val payments: MutableList<Payment> = mutableListOf(),
    val allocations: MutableList<Allocation> = mutableListOf(),
    val purchases: MutableList<Purchase> = mutableListOf(),
    val supplierPayments: MutableList<SupplierPayment> = mutableListOf(),
    val expenses: MutableList<Expense> = mutableListOf(),
    val adjustments: MutableList<Adjustment> = mutableListOf(),
    val returns: MutableList<Return> = mutableListOf(),
    val transfers: MutableList<Transfer> = mutableListOf(),
    val audit: MutableList<Audit> = mutableListOf()
) {
    fun toJson(): String = JSON.encodeToString(this)
    fun deepCopy(): State = fromJson(toJson())
    companion object {
        val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun fromJson(s: String): State = JSON.decodeFromString(serializer(), s)
    }
}

class BusinessException(message: String) : Exception(message)
fun fail(msg: String): Nothing = throw BusinessException(msg)
fun need(cond: Boolean, msg: String) { if (!cond) fail(msg) }
