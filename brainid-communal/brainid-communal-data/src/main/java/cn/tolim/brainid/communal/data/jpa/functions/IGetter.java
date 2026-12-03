package cn.tolim.brainid.communal.data.jpa.functions;

import java.io.Serializable;

@FunctionalInterface
public interface IGetter<T> extends Serializable {

    Object get(T entity);
}
