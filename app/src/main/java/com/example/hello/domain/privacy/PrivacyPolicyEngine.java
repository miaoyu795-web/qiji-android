package com.example.hello.domain.privacy;

import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.local.entity.UserEntity;

public final class PrivacyPolicyEngine {
    /** 论坛内容对已登录用户开放，与骑行和最佳记录的分享设置独立。 */
    public boolean canViewForum(String viewerUserId) {
        return valid(viewerUserId);
    }

    public boolean canManageForumContent(String viewerUserId, String authorUserId) {
        return isOwner(viewerUserId, authorUserId);
    }

    public boolean canViewRides(String viewerUserId, String targetUserId, UserEntity targetUser) {
        return isOwner(viewerUserId, targetUserId)
                || (matches(viewerUserId, targetUserId, targetUser) && targetUser.shareRides);
    }

    public boolean canViewBestRecords(String viewerUserId, String targetUserId, UserEntity targetUser) {
        return isOwner(viewerUserId, targetUserId)
                || (matches(viewerUserId, targetUserId, targetUser) && targetUser.shareBestRecords);
    }

    public boolean canViewRide(String viewerUserId, RideEntity ride, UserEntity targetUser) {
        if (ride == null) {
            return false;
        }
        if (isOwner(viewerUserId, ride.userId)) {
            return true;
        }
        return ride.isPublic && canViewRides(viewerUserId, ride.userId, targetUser);
    }

    private boolean isOwner(String viewer, String target) {
        return valid(viewer) && viewer.equals(target);
    }

    private boolean matches(String viewer, String target, UserEntity user) {
        return valid(viewer) && valid(target) && user != null && target.equals(user.userId);
    }

    private boolean valid(String id) {
        return id != null && !id.trim().isEmpty();
    }
}
