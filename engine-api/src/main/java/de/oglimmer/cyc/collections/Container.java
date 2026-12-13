package de.oglimmer.cyc.collections;

import java.util.Iterator;

public interface Container<T> extends Iterable<T> {

	int size();

	void each(ForEach r);

	Iterator<T> iterator();

	T get(int index);

}
