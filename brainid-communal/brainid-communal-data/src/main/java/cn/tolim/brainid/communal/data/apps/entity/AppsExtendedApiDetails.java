package cn.tolim.brainid.communal.data.apps.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;

@Entity
@Table(name = "brainid_apps_extended_api_details")
public class AppsExtendedApiDetails extends Apps implements Serializable {

    private static final long serialVersionUID = -4272290765948322084L;


}
