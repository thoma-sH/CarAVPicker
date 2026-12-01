# PartListRoute carries a PartCategory. Navigation finds an enum argument by its class name,
# so R8 must not rename it.
-keep enum com.caravpicker.core.domain.PartCategory { *; }
