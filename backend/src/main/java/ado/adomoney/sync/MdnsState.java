package ado.adomoney.sync;

import org.springframework.stereotype.Component;

@Component
public class MdnsState {

    public static final String SERVICE_TYPE = "_ado-money._tcp.local.";

    private volatile boolean advertising;

    public boolean isAdvertising() {
        return advertising;
    }

    void setAdvertising(boolean advertising) {
        this.advertising = advertising;
    }
}
