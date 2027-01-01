package com.github.angads25.filepicker.model;

public final class StorageItem {
    private final String mName;
    private final String mAbsolutePath;
    private final boolean mDirectory;
    private final long mSizeBytes;

    public StorageItem(String name, String absolutePath, boolean directory, long sizeBytes) {
        mName = name != null ? name : "";
        mAbsolutePath = absolutePath != null ? absolutePath : "";
        mDirectory = directory;
        mSizeBytes = Math.max(0L, sizeBytes);
    }

    public String getName() {
        return mName;
    }

    public String getAbsolutePath() {
        return mAbsolutePath;
    }

    public boolean isDirectory() {
        return mDirectory;
    }

    public long getSizeBytes() {
        return mSizeBytes;
    }
}
