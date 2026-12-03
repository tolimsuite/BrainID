package cn.tolim.brainid.communal.data.authz.decision;

public interface DataPolicyEvaluator {

    DataDecision evaluate(
            DecisionContext context,
            AuthorizationApplication application,
            DataRequest request);
}
