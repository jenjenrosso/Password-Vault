package com.mskaraoglu.passwordvault.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootDetectorTest {

    @Test
    fun `stock Android proc mounts do not trigger false positive root warning`() {
        val stockMounts = sequenceOf(
            "/dev/block/dm-0 / ext4 ro,seclabel,relatime 0 0",
            "/dev/block/dm-1 /system ext4 ro,seclabel,relatime 0 0",
            "/dev/block/dm-2 /vendor ext4 ro,seclabel,relatime 0 0",
            "tmpfs /etc tmpfs rw,seclabel,nosuid,nodev,noexec,relatime 0 0",
            "/dev/block/sda1 /data/system ext4 rw,seclabel,nosuid,nodev,noatime 0 0",
            "overlay /system_ext overlay ro,context=u:object_r:system_file:s0 0 0"
        )

        assertFalse(RootDetector.hasWritableSystemMount(stockMounts))
    }

    @Test
    fun `writable system partition is accurately detected`() {
        val rootedMounts = sequenceOf(
            "/dev/block/dm-1 /system ext4 rw,seclabel,relatime 0 0",
            "/dev/block/dm-2 /vendor ext4 ro,seclabel,relatime 0 0"
        )

        assertTrue(RootDetector.hasWritableSystemMount(rootedMounts))
    }
}
