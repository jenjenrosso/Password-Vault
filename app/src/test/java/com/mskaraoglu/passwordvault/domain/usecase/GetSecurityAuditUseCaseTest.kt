package com.mskaraoglu.passwordvault.domain.usecase

import com.mskaraoglu.passwordvault.domain.model.PasswordHistory
import com.mskaraoglu.passwordvault.domain.model.PasswordStrength
import com.mskaraoglu.passwordvault.domain.model.Platform
import com.mskaraoglu.passwordvault.domain.repository.PasswordHistoryRepository
import com.mskaraoglu.passwordvault.domain.repository.PlatformRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetSecurityAuditUseCaseTest {

    @Test
    fun `audit detects reused and weak passwords and lowers security score`() = runTest {
        val platformRepo = mockk<PlatformRepository>()
        val historyRepo = mockk<PasswordHistoryRepository>()

        val p1 = Platform(id = 1, platformName = "Instagram", passwordStrengthScore = 30, passwordStrength = PasswordStrength.WEAK)
        val p2 = Platform(id = 2, platformName = "Netflix", passwordStrengthScore = 30, passwordStrength = PasswordStrength.WEAK)
        val p3 = Platform(id = 3, platformName = "Garanti BBVA", passwordStrengthScore = 90, passwordStrength = PasswordStrength.VERY_STRONG)

        every { platformRepo.getAllPlatforms(any()) } returns flowOf(listOf(p1, p2, p3))
        coEvery { historyRepo.getCurrentPassword(1) } returns PasswordHistory(id = 1, platformId = 1, password = "weak", passwordHash = "same_hash", isCurrent = true)
        coEvery { historyRepo.getCurrentPassword(2) } returns PasswordHistory(id = 2, platformId = 2, password = "weak", passwordHash = "same_hash", isCurrent = true)
        coEvery { historyRepo.getCurrentPassword(3) } returns PasswordHistory(id = 3, platformId = 3, password = "strong", passwordHash = "unique_hash", isCurrent = true)

        val useCase = GetSecurityAuditUseCase(platformRepo, historyRepo)
        val result = useCase().getOrThrow()

        assertEquals(1, result.reusedPasswords.size)
        assertEquals(2, result.reusedPasswords.first().usageCount)
        assertEquals(2, result.weakPasswords.size)
        // 100 - (2 * 10 weak) - (1 * 15 reused) = 65
        assertEquals(65, result.totalScore)
    }

    @Test
    fun `audit returns 100 when all passwords are strong and unique`() = runTest {
        val platformRepo = mockk<PlatformRepository>()
        val historyRepo = mockk<PasswordHistoryRepository>()

        val p1 = Platform(id = 1, platformName = "GitHub", passwordStrengthScore = 95, passwordStrength = PasswordStrength.VERY_STRONG)
        every { platformRepo.getAllPlatforms(any()) } returns flowOf(listOf(p1))
        coEvery { historyRepo.getCurrentPassword(1) } returns PasswordHistory(id = 1, platformId = 1, password = "x", passwordHash = "h1", isCurrent = true)

        val useCase = GetSecurityAuditUseCase(platformRepo, historyRepo)
        val result = useCase().getOrThrow()

        assertTrue(result.reusedPasswords.isEmpty())
        assertTrue(result.weakPasswords.isEmpty())
        assertEquals(100, result.totalScore)
    }
}
