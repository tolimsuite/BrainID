# Database Patches

Schema changes are managed by Liquibase from
`brainid-communal/brainid-communal-datasource/src/main/resources/db/changelog`.
The patches that used to live in this directory were merged into the baseline changeset with id
`1`. Do not apply DDL out of band; append a new Liquibase changeset instead.
