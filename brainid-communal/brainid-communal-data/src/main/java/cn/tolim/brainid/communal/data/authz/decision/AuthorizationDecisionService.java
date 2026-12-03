package cn.tolim.brainid.communal.data.authz.decision;

public interface AuthorizationDecisionService {

    DecisionResult decide(DecisionContext context, DecisionRequest request);

    AuthorizationSnapshot snapshot(DecisionContext context);
}
