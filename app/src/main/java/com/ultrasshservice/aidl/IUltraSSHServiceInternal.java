package com.ultrasshservice.aidl;

public interface IUltraSSHServiceInternal extends android.os.IInterface {

    abstract class Stub extends android.os.Binder
            implements com.ultrasshservice.aidl.IUltraSSHServiceInternal {
        private static final java.lang.String DESCRIPTOR = "com.ultrasshservice.aidl.IUltraSSHServiceInternal";

        public Stub() {
            this.attachInterface(this, DESCRIPTOR);
        }

        @Override
        public android.os.IBinder asBinder() {
            return this;
        }

        @Override
        public boolean onTransact(int code, android.os.Parcel data, android.os.Parcel reply, int flags)
                throws android.os.RemoteException {
            java.lang.String descriptor = DESCRIPTOR;
            switch (code) {
                case INTERFACE_TRANSACTION: {
                    reply.writeString(descriptor);
                    return true;
                }
                case TRANSACTION_stopVPN: {
                    data.enforceInterface(descriptor);
                    this.stopVPN();
                    reply.writeNoException();
                    return true;
                }
                default: {
                    return super.onTransact(code, data, reply, flags);
                }
            }
        }

        static final int TRANSACTION_stopVPN = (android.os.IBinder.FIRST_CALL_TRANSACTION);
    }

    void stopVPN() throws android.os.RemoteException;
}
