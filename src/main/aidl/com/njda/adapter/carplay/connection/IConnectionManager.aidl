package com.njda.adapter.carplay.connection;

interface IConnectionManager {
    void registerSessionListener(IBinder listener);

    void registerControlListener(IBinder listener);

    boolean isCarplayConnected();

    void requestCpForeground(String packageName, int value);

    void requestCpBackground(boolean background);

    void responseCarplayConnect(boolean confirmed);

    void whetherInSearchingCarplayPage(boolean searching);
}
