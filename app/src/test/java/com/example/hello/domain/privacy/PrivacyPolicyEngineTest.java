package com.example.hello.domain.privacy;

import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.local.entity.UserEntity;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PrivacyPolicyEngineTest {
    private final PrivacyPolicyEngine policy = new PrivacyPolicyEngine();
    private final UserEntity user = new UserEntity("owner");
    private final RideEntity ride = new RideEntity("ride", user.userId);

    @Test
    public void ownerAlwaysHasAccess() {
        assertTrue(policy.canViewRide("owner", ride, user));
        assertTrue(policy.canViewBestRecords("owner", "owner", user));
        assertTrue(policy.canViewRides("owner", "owner", null));
    }

    @Test
    public void publicRideCannotOverrideGlobalSwitch() {
        ride.isPublic = true;
        assertFalse(policy.canViewRide("viewer", ride, user));
        assertFalse(policy.canViewBestRecords("viewer", "owner", user));
    }

    @Test
    public void switchesAreIndependentAndPrivateRidesStayPrivate() {
        user.shareRides = true;
        assertTrue(policy.canViewRides("viewer", "owner", user));
        assertFalse(policy.canViewRide("viewer", ride, user));
        ride.isPublic = true;
        assertTrue(policy.canViewRide("viewer", ride, user));
        assertFalse(policy.canViewBestRecords("viewer", "owner", user));
        user.shareBestRecords = true;
        user.shareRides = false;
        assertTrue(policy.canViewBestRecords("viewer", "owner", user));
        assertFalse(policy.canViewRide("viewer", ride, user));
    }

    @Test
    public void missingRideOrWrongProfileCannotGrantAccess() {
        user.shareRides = true;
        assertFalse(policy.canViewRide("owner", null, user));
        RideEntity otherRide = new RideEntity("otherRide", "other");
        otherRide.isPublic = true;
        assertFalse(policy.canViewRide("viewer", otherRide, user));
        assertFalse(policy.canViewRide("viewer", otherRide, null));
        assertTrue(policy.canViewRide("other", otherRide, null));
    }

    @Test
    public void unknownOrMismatchedIdentitiesFailClosed() {
        user.shareRides = true;
        user.shareBestRecords = true;
        assertFalse(policy.canViewRides("viewer", "owner", null));
        assertFalse(policy.canViewRides("viewer", "other", user));
        assertFalse(policy.canViewBestRecords("viewer", "other", user));
        assertFalse(policy.canViewRides(null, "owner", user));
        assertFalse(policy.canViewBestRecords("", "", null));
    }
}
