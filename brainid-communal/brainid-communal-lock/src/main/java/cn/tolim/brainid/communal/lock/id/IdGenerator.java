package cn.tolim.brainid.communal.lock.id;

public interface IdGenerator {

    long nextId();

    String nextIdString();
}
