package com.liskovsoft.mediaserviceinterfaces.data;

public final class SponsorSegment {
    private final String mUuid;
    private final String mCategory;
    private final String mActionType;
    private final long mStartMs;
    private final long mEndMs;
    private final int mVotes;
    private final boolean mLocked;

    public SponsorSegment(
            String uuid,
            String category,
            String actionType,
            long startMs,
            long endMs,
            int votes,
            boolean locked
    ) {
        mUuid = uuid != null ? uuid : "";
        mCategory = category != null ? category : "sponsor";
        mActionType = actionType != null ? actionType : "skip";
        mStartMs = Math.max(0L, startMs);
        mEndMs = Math.max(mStartMs, endMs);
        mVotes = votes;
        mLocked = locked;
    }

    public String getUuid() { return mUuid; }
    public String getCategory() { return mCategory; }
    public String getActionType() { return mActionType; }
    public long getStartMs() { return mStartMs; }
    public long getEndMs() { return mEndMs; }
    public int getVotes() { return mVotes; }
    public boolean isLocked() { return mLocked; }

    public boolean containsPosition(long positionMs) {
        return positionMs >= mStartMs && positionMs < mEndMs;
    }
}
