/*
Copyright 2009 Hauke Rehfeld


This file is part of QuakeInjector.

QuakeInjector is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

QuakeInjector is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with QuakeInjector.  If not, see <http://www.gnu.org/licenses/>.
*/
package de.haukerehfeld.quakeinjector.guimodel;
import de.haukerehfeld.quakeinjector.model.ModLabels;
import de.haukerehfeld.quakeinjector.model.Package;
import java.util.Date;

/**
 * Enum for the table columns. Saves all info about them.
 */
public enum Column {
	INSTALLED("") {
		public Object getData(Package p, ModLabels mods) {
			return Boolean.valueOf(p.isInstalled());
		}
		public Class<? extends Object> getColumnClass() { return Boolean.class; }
	},
	NAME("Name") {
		public Object getData(Package p, ModLabels mods) {
			return p.getId();
		}
		public Class<? extends Object> getColumnClass() { return String.class; }
	},
	/** Which mod the package is for ({@link ModLabels}), left of the title. */
	MOD("Mod") {
		public Object getData(Package p, ModLabels mods) {
			return ModBadge.of(mods.labelOf(p));
		}
		public Class<? extends Object> getColumnClass() { return ModBadge.class; }
	},
	TITLE("Title") {
		public Object getData(Package p, ModLabels mods) {
			return p.getTitle();
		}
		public Class<? extends Object> getColumnClass() { return String.class; }
	},
	AUTHOR("Author") {
		public Object getData(Package p, ModLabels mods) {
			return p.getAuthor();
		}
		public Class<? extends Object> getColumnClass() { return String.class; }
	},
	RELEASEDATE("Released") {
		public Object getData(Package p, ModLabels mods) {
			return p.getDate();
		}
		public Class<? extends Object> getColumnClass() { return Date.class; }
	},
	SIZE("Size (MB)") {
		public Object getData(Package p, ModLabels mods) {
			return Math.round(10.0 * p.getSize() / (1024.0)) / 10.0;
		}
		public Class<? extends Object> getColumnClass() { return Integer.class; }
	};

	public String header;

	private Column(String header) {
		this.header = header;
	}

	/** @param mods the mod labels of the list the package is in */
	public abstract Object getData(Package p, ModLabels mods);

	public abstract Class<? extends Object> getColumnClass();

	public static int getColumnNumber(Column c) {
		return java.util.Arrays.binarySearch(values(), c);
	}

	public static Column getColumn(int column) {
		Column[] values = values();
		if (values.length <= column) {
			throw new RuntimeException("Unknown Column");
		}
		return values[column];
	}

	public static int count() {
		return values().length;
	}
}
