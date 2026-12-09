function setColors(scope, profileScaleColorMap) {
    var fields = scope.querySelectorAll('.riskScoreField');
    fields.forEach(function(field, index) {
        var consequence = field.dataset.consequence;
        var probability = field.dataset.probability;
        var color = profileScaleColorMap[consequence + "," + probability];
        updateColorFor(field, color);
    });

}

function updateColorFor(elem, color) {
    elem.style.backgroundColor = color;
    elem.style.color = foregroundColorForHex(color);
}

function setBeforeNumbers(scope, profileRiskProfiles) {
    profileRiskProfiles.forEach(function(riskProfile, index) {
        var matchingField = scope.querySelector('#before' + riskProfile.consequence + '\\,' + riskProfile.probability);
        if (matchingField.textContent.trim() === "") {
            matchingField.textContent = (riskProfile.index + 1);
        } else {
            matchingField.textContent = matchingField.textContent + ', ' + (riskProfile.index+1);
        }
    });
}

function setAfterNumbers(scope, profileRiskProfiles) {
    profileRiskProfiles.forEach(function(riskProfile, index) {
        var residualValues = false;
        var consequence = riskProfile.consequence;
        var probability = riskProfile.probability;
        if (riskProfile.residualConsequence !== -1 && riskProfile.residualProbability !== -1) {
            consequence = riskProfile.residualConsequence;
            probability = riskProfile.residualProbability;
            residualValues = true;
        }

        var matchingField = scope.querySelector('#after' + consequence + '\\,' + probability);
        if (matchingField.textContent.trim() === "") {
            matchingField.textContent = (riskProfile.index+1) + (residualValues ? '*' : '');
        } else {
            matchingField.textContent = matchingField.textContent + ', ' + (riskProfile.index+1) + (residualValues ? '*' : '');
        }
    });
}

function profilePageLoaded(scope, profileScaleColorMap, profileRiskProfiles) {
    var effectiveScope = scope || document;
    var effectiveScaleColorMap = profileScaleColorMap || scaleColorMap;
    var effectiveRiskProfiles = profileRiskProfiles || riskProfiles;
    setColors(effectiveScope, effectiveScaleColorMap);
    setBeforeNumbers(effectiveScope, effectiveRiskProfiles);
    setAfterNumbers(effectiveScope, effectiveRiskProfiles);

}
