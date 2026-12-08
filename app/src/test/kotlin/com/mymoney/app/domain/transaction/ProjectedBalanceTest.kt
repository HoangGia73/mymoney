package com.mymoney.app.domain.transaction

import com.mymoney.app.domain.model.*
import com.mymoney.app.model.TransactionType
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ProjectedBalanceTest {
  private fun original(type: TransactionType, amount: Long) = TransactionItem("id",type,amount,null,null,null,"a","A",LedgerDirection.OUT,
    if(type==TransactionType.TRANSFER) "b" else null,null,Instant.EPOCH,null,TransactionSource.MANUAL,null,Instant.EPOCH,Instant.EPOCH)
  @Test fun editExpenseReversesOldDebit() {
    assertEquals(920L,projectedBalance(950,"a",original(TransactionType.EXPENSE,50),TransactionType.EXPENSE,"a",null,80))
    assertEquals(0L,projectedBalance(0,"a",original(TransactionType.EXPENSE,1000),TransactionType.EXPENSE,"a",null,1000))
  }
  @Test fun editIncomeReversesOldCredit() {
    assertEquals(1080L,projectedBalance(1050,"a",original(TransactionType.INCOME,50),TransactionType.INCOME,"a",null,80))
  }
  @Test fun transferReversesBothLegsAndSupportsAccountSwap() {
    val old=original(TransactionType.TRANSFER,200)
    assertEquals(700L,projectedBalance(800,"a",old,TransactionType.TRANSFER,"a","b",300))
    assertEquals(300L,projectedBalance(200,"b",old,TransactionType.TRANSFER,"a","b",300))
    assertEquals(1300L,projectedBalance(800,"a",old,TransactionType.TRANSFER,"b","a",300))
    assertNull(projectedBalance(200,"b",old,TransactionType.TRANSFER,"b","a",300))
  }
  @Test fun boundariesRejectOverflowAndNegativeProjection() {
    assertEquals(Long.MAX_VALUE, projectedBalance(Long.MAX_VALUE,"a",original(TransactionType.EXPENSE,1),TransactionType.EXPENSE,"a",null,1))
    assertNull(projectedBalance(Long.MAX_VALUE,"a",null,TransactionType.INCOME,"a",null,1))
    assertNull(projectedBalance(0,"a",null,TransactionType.EXPENSE,"a",null,1))
  }
}

