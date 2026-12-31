package ado.adomoney.sync;

public class SyncRejectedException extends RuntimeException {

    public SyncRejectedException(String message) {
        super(message);
    }

    public SyncRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
