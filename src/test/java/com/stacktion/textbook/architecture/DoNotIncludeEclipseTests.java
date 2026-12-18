package com.stacktion.textbook.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;

public class DoNotIncludeEclipseTests implements ImportOption {
    @Override
    public boolean includes(Location location) {
        return !location.contains("/bin/test/");
    }
}
