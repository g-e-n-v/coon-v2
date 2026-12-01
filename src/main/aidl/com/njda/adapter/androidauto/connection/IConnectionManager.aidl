package com.njda.adapter.androidauto.connection;

interface IConnectionManager {
    void registerSessionListener(IBinder listener);

    void registerControlListener(IBinder listener);

    boolean isAndroidAutoConnected();

    void responseAndroidAutoConnect(boolean confirmed);

    void requestAAForeground(String packageName, int value);
}
