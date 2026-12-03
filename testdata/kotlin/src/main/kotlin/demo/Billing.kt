package demo

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class Billing(private val repo: InvoiceRepository) {

    fun run(id: Long) {
        settle(id)
    }

    @Transactional
    fun settle(id: Long) {
        repo.settle(id)
    }

    @Transactional
    private fun hidden(id: Long) {
        repo.touch(id)
    }
}
